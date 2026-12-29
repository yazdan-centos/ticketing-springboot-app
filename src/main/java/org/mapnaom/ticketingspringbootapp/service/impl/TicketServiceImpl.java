package org.mapnaom.ticketingspringbootapp.service.impl;

import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.ticket.*;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.enums.*;
import org.mapnaom.ticketingspringbootapp.entity.*;
import org.mapnaom.ticketingspringbootapp.repository.*;
import org.mapnaom.ticketingspringbootapp.mapper.*;
import org.mapnaom.ticketingspringbootapp.dto.notification.TicketReplyNotification;
import org.mapnaom.ticketingspringbootapp.notification.TicketReplyCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;
import java.time.*;
import java.util.*;
import org.mapnaom.ticketingspringbootapp.service.BusinessException;
import org.mapnaom.ticketingspringbootapp.service.InvalidFieldException;
import org.springframework.http.HttpStatus;

@Service
@Transactional
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {
    private final CommentAttachmentRepository attachments;
    private final TicketRepository tickets;
    private final TicketCommentRepository comments;
    private final TicketMapper mapper;
    private final TicketCommentMapper commentMapper;
    private final UserRepository users;
    private final CustomerRepository customers;
    private final ContractRepository contracts;
    private final CategoryRepository categories;
    private final ApplicationEventPublisher events;
    private final TicketReplyRecipients replyRecipients;

    static boolean visible(AuthUser caller, Ticket ticket) {
        return ServiceSupport.has(caller, PermissionKey.TICKETS_VIEW_ALL)
                || ticket.getCreatedBy().getId() == caller.id()
                || ticket.getAssignee() != null && ticket.getAssignee().getId() == caller.id()
                || Objects.equals(caller.customerId(), ticket.getCustomer().getId());
    }

    private Ticket load(AuthUser caller, long id, boolean write) {
        return (write ? tickets.lockById(id) : tickets.findById(id))
                .filter(row -> visible(caller, row)).orElseThrow(ServiceSupport::missing);
    }

    private TicketDetail detail(AuthUser caller, Ticket ticket) {
        var files = attachments.list(ticket.getId(), ServiceSupport.has(caller, PermissionKey.TICKETS_INTERNAL_NOTES));
        var visibleComments = ticket.getComments().stream()
                .filter(c -> !c.isInternal() || ServiceSupport.has(caller, PermissionKey.TICKETS_INTERNAL_NOTES))
                .sorted(Comparator.comparing(TicketComment::getCreatedAt).thenComparing(TicketComment::getId))
                .map(comment -> commentMapper.toDto(comment, files.getOrDefault(comment.getId(), List.of()))).toList();
        return mapper.detail(mapper.toDto(ticket), visibleComments);
    }

    @Override
    public PageResponse<TicketDto> list(AuthUser caller, Map<String, String> query) {
        ListQuery q = new ListQuery(query);
        LocalDate from = q.date("createdFrom");
        LocalDate to = q.date("createdTo");
        var rows = tickets.findAll().stream().filter(t -> visible(caller, t)).map(mapper::toDto)
                .filter(t -> q.exact("status", t.status()) && q.exact("priority", t.priority())
                        && q.id("assigneeId", t.assigneeId()) && q.id("customerId", t.customerId())
                        && q.id("contractId", t.contractId()) && q.id("categoryId", t.categoryId())
                        && q.search(t.code(), t.title(), t.customerName()))
                .filter(t -> {
                    LocalDate day = t.createdAt().atZone(ZoneOffset.UTC).toLocalDate();
                    return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to));
                }).toList();
        return q.page(rows, "createdAt,desc");
    }

    @Override
    public TicketDetail get(AuthUser caller, long id) {
        return detail(caller, load(caller, id, false));
    }

    private User assignee(Long id) {
        if (id == null) return null;
        if (id <= 0) throw new InvalidFieldException("assigneeId", "شناسه کاربر معتبر نیست.");
        return users.lockById(id).filter(u -> u.isActive() && u.getRole() != Role.CUSTOMER)
                .orElseThrow(() -> new InvalidFieldException("assigneeId", "مسئول تیکت باید کاربر فعال واحد پشتیبانی باشد."));
    }

    private static Long userId(User user) {
        return user == null ? null : user.getId();
    }

    /** New customer intake is OPEN; staff-created tickets are already triaged. */
    static TicketStatus initialStatus(Role callerRole, boolean assigned) {
        if (assigned) return TicketStatus.IN_PROGRESS;
        return callerRole == Role.CUSTOMER ? TicketStatus.OPEN : TicketStatus.UNASSIGNED;
    }

    /** Assignment always moves a non-closed ticket to IN_PROGRESS; unassigning returns active work to UNASSIGNED. */
    static TicketStatus statusAfterAssignment(TicketStatus current, boolean assigned) {
        if (assigned) return TicketStatus.IN_PROGRESS;
        return current == TicketStatus.IN_PROGRESS ? TicketStatus.UNASSIGNED : current;
    }

    static boolean canResolve(TicketStatus current) {
        return current == TicketStatus.OPEN
                || current == TicketStatus.UNASSIGNED
                || current == TicketStatus.IN_PROGRESS;
    }

    static boolean canClose(TicketStatus current) {
        return current != TicketStatus.CLOSED;
    }

    private static void requireMutable(Ticket ticket) {
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw ServiceSupport.conflict("این تیکت قبلاً بسته شده است.");
        }
    }

    private static void requireSupportAgent(AuthUser caller) {
        if (caller.role() == Role.CUSTOMER || !ServiceSupport.has(caller, PermissionKey.TICKETS_CHANGE_STATUS)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "مجوز تغییر وضعیت تیکت را ندارید.");
        }
    }

    private void edit(AuthUser caller, Ticket ticket, TicketRequest request) {
        long customerId = caller.customerId() == null ? request.customerId() : caller.customerId();
        if (customerId <= 0) throw new InvalidFieldException("customerId", "شناسه مشتری معتبر نیست.");
        ticket.setCustomer(ServiceSupport.reference(customers, customerId, "customerId"));
        ticket.setCategory(ServiceSupport.reference(categories, request.categoryId(), "categoryId"));
        Contract contract = request.contractId() == null ? null : contracts.lockById(request.contractId())
                .orElseThrow(() -> new InvalidFieldException("contractId", "قرارداد انتخاب‌شده یافت نشد."));
        if (contract != null && contract.getCustomer().getId() != customerId) throw new InvalidFieldException("contractId", "قرارداد انتخاب‌شده متعلق به این مشتری نیست.");
        ticket.setContract(contract);
        if (ServiceSupport.has(caller, PermissionKey.TICKETS_ASSIGN)) {
            User nextAssignee = assignee(request.assigneeId());
            boolean changed = !Objects.equals(userId(ticket.getAssignee()), userId(nextAssignee));
            ticket.setAssignee(nextAssignee);
            if (ticket.getId() != null && changed) {
                ticket.setStatus(statusAfterAssignment(ticket.getStatus(), nextAssignee != null));
                if (nextAssignee != null) ticket.setResolvedAt(null);
            }
        }
        mapper.update(request, ticket);
        if (ticket.getId() != null) touch(ticket);
    }

    private static void touch(Ticket ticket) {
        Instant now = Instant.now();
        ticket.setUpdatedAt(now.isAfter(ticket.getUpdatedAt()) ? now : ticket.getUpdatedAt().plusNanos(1000));
    }

    @Override
    public TicketDetail create(AuthUser caller, TicketRequest request) {
        Ticket ticket = new Ticket();
        edit(caller, ticket, request);
        ticket.setCreatedBy(ServiceSupport.reference(users, caller.id(), "userId"));
        ticket.setStatus(initialStatus(caller.role(), ticket.getAssignee() != null));
        // The identity is assigned by PostgreSQL on insert. Replace this value in the same transaction.
        String temporaryCode;
        do {
            temporaryCode = UUID.randomUUID().toString().substring(0, 20);
        } while (tickets.existsByCode(temporaryCode));
        ticket.setCode(temporaryCode);
        tickets.saveAndFlush(ticket);
        String code = "TKT-" + (1000L + ticket.getId());
        if (code.length() > 20) throw ServiceSupport.conflict("کد تولیدشده برای تیکت بیش از حد طولانی است.");
        if (tickets.existsByCode(code)) throw ServiceSupport.conflict("کد تیکت قبلاً ثبت شده است.");
        ticket.setCode(code);
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public TicketDetail create(AuthUser caller, TicketRequest request, List<MultipartFile> files) {
        TicketDetail created = create(caller, request);
        if (files.isEmpty()) return created;
        // Attachments belong to comments, so the files are stored on an opening public comment.
        saveComment(caller, created.id(), new CommentRequest("فایل‌های پیوست تیکت", false), files, false);
        tickets.flush();
        return get(caller, created.id());
    }

    @Override
    public TicketDetail update(AuthUser caller, long id, TicketRequest request) {
        Ticket ticket = load(caller, id, true);
        requireMutable(ticket);
        edit(caller, ticket, request);
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public void delete(AuthUser caller, long id) {
        Ticket ticket = load(caller, id, true);
        requireMutable(ticket);
        tickets.delete(ticket);
    }

    @Override
    public TicketDetail resolve(AuthUser caller, long id) {
        requireSupportAgent(caller);
        Ticket ticket = load(caller, id, true);
        requireMutable(ticket);
        if (!canResolve(ticket.getStatus())) throw ServiceSupport.conflict("این تیکت قبلاً حل شده است.");
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(Instant.now());
        touch(ticket);
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public TicketDetail close(AuthUser caller, long id) {
        requireSupportAgent(caller);
        Ticket ticket = load(caller, id, true);
        requireMutable(ticket);
        if (!canClose(ticket.getStatus())) throw ServiceSupport.conflict("این تیکت قبلاً بسته شده است.");
        ticket.setStatus(TicketStatus.CLOSED);
        touch(ticket);
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public TicketDetail assign(AuthUser caller, long id, AssignRequest request) {
        Ticket ticket = load(caller, id, true);
        requireMutable(ticket);
        User nextAssignee = assignee(request.assigneeId());
        ticket.setAssignee(nextAssignee);
        ticket.setStatus(statusAfterAssignment(ticket.getStatus(), nextAssignee != null));
        if (nextAssignee != null) ticket.setResolvedAt(null);
        touch(ticket);
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public int closeResolvedBefore(Instant cutoff) {
        if (cutoff == null) throw new IllegalArgumentException("cutoff is required");
        int closed = 0;
        for (Long id : tickets.findIdsForAutoClose(TicketStatus.RESOLVED, cutoff)) {
            Ticket ticket = tickets.lockById(id).orElse(null);
            if (ticket == null || ticket.getStatus() != TicketStatus.RESOLVED) continue;
            if (ticket.getResolvedAt() == null || ticket.getResolvedAt().isAfter(cutoff)) continue;
            ticket.setStatus(TicketStatus.CLOSED);
            touch(ticket);
            closed++;
        }
        if (closed > 0) tickets.flush();
        return closed;
    }

    @Override
    public TicketCommentDto addComment(AuthUser caller, long id, CommentRequest request, List<MultipartFile> files) {
        return saveComment(caller, id, request, files, true);
    }

    private TicketCommentDto saveComment(AuthUser caller, long id, CommentRequest request,
                                         List<MultipartFile> files, boolean notifyRecipients) {
        Ticket ticket = load(caller, id, true);
        requireMutable(ticket);
        if (request.internal() && !ServiceSupport.has(caller, PermissionKey.TICKETS_INTERNAL_NOTES)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "مجوز ثبت یادداشت داخلی را ندارید.");
        }
        if (files.size() > 5) {
            throw new BusinessException(HttpStatus.CONTENT_TOO_LARGE, "ارسال بیش از پنج فایل مجاز نیست.");
        }
        if (files.stream().anyMatch(file -> file.getSize() > 10L * 1024 * 1024)) {
            throw new BusinessException(HttpStatus.CONTENT_TOO_LARGE, "حجم یکی از پیوست‌ها بیش از ۱۰ مگابایت است.");
        }
        TicketComment comment = new TicketComment();
        comment.setTicket(ticket);
        comment.setAuthor(ServiceSupport.reference(users, caller.id(), "userId"));
        comment.setAuthorRole(caller.role());
        comment.setAuthorName(caller.fullName());
        comment.setInternal(request.internal());
        comment.setBody(request.body().strip());
        comments.saveAndFlush(comment);
        ticket.getComments().add(comment);
        touch(ticket);
        List<AttachmentDto> saved = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = Objects.toString(file.getOriginalFilename(), "").replace('\\', '/');
            name = name.substring(name.lastIndexOf('/') + 1).strip();
            if (name.isBlank() || name.length() > 255 || name.chars().anyMatch(Character::isISOControl)) {
                throw new InvalidFieldException("files", "نام فایل پیوست معتبر نیست.");
            }
            saved.add(attachments.save(comment.getId(), name, file));
        }
        if (notifyRecipients && !request.internal()) {
            publishReplyNotification(ticket, comment, caller);
        }
        return commentMapper.toDto(comment, saved);
    }

    private void publishReplyNotification(Ticket ticket, TicketComment comment, AuthUser caller) {
        List<Long> recipients = replyRecipients.resolve(ticket, caller);
        if (recipients.isEmpty()) return;
        Instant occurredAt = comment.getCreatedAt() == null ? Instant.now() : comment.getCreatedAt();
        var notification = new TicketReplyNotification(
                UUID.randomUUID().toString(),
                ticket.getId(),
                ticket.getCode(),
                ticket.getTitle(),
                occurredAt,
                caller.role(),
                ticket.getAssignee() == null ? null : ticket.getAssignee().getId(),
                ticket.getPriority());
        events.publishEvent(new TicketReplyCreatedEvent(recipients, notification));
    }

    @Override
    @Transactional(readOnly = true)
    public AttachmentDownload download(AuthUser caller, long ticketId, long attachmentId) {
        load(caller, ticketId, false);
        return attachments.download(ticketId, attachmentId, ServiceSupport.has(caller, PermissionKey.TICKETS_INTERNAL_NOTES))
                .orElseThrow(ServiceSupport::missing);
    }
}
