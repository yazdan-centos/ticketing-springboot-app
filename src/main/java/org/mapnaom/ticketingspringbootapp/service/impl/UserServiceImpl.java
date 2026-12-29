package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.UserService;
import org.mapnaom.ticketingspringbootapp.service.InvalidFieldException;
import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketCommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.user.*;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.mapper.UserMapper;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.springframework.security.crypto.password.PasswordEncoder;

@Service
@Transactional
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository repository;
    private final TicketRepository tickets;
    private final TicketCommentRepository ticketComments;
    private final UserMapper mapper;
    private final CustomerRepository customers;
    private final PasswordEncoder passwords;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserDto> list(AuthUser caller, Map<String, String> query) {
        ListQuery q = new ListQuery(query);
        var rows = repository.findAll().stream().map(mapper::toDto)
                .filter(row -> (ServiceSupport.has(caller, PermissionKey.USERS_VIEW) || row.role() != Role.CUSTOMER)
                        && q.active(row.active()) && q.exact("role", row.role())
                        && q.search(row.username(), row.fullName(), row.email())).toList();
        return q.page(rows, "id,asc");
    }

    @Override
    @Transactional(readOnly = true)
    public UserDto get(AuthUser caller, long id) {
        return mapper.toDto(ServiceSupport.get(repository, id));
    }

    @Override
    public UserDto create(AuthUser caller, UserRequest request) {
        return save(new User(), request);
    }

    @Override
    public UserDto update(AuthUser caller, long id, UserRequest request) {
        var row = repository.lockById(id).orElseThrow(ServiceSupport::missing);
        ServiceSupport.requireVersion(request.version(), row.getVersion());
        return save(row, request);
    }

    private UserDto save(User row, UserRequest request) {
        ServiceSupport.requireUnique(repository.idByUsername(request.username()), row.getId(), "username");
        ServiceSupport.requireUnique(repository.idByEmail(request.email()), row.getId(), "email");
        String phone = ServiceSupport.phone(request.phone(), false);
        Customer customer = null;
        if (request.role() == Role.CUSTOMER) {
            if (request.customerId() == null) {
                throw new InvalidFieldException("customerId", "برای نقش مشتری باید یک مشتری انتخاب کنید.");
            }
            customer = customers.findById(request.customerId())
                    .orElseThrow(() -> new InvalidFieldException("customerId", "مشتری انتخاب‌شده یافت نشد."));
        }
        mapper.update(request, row);
        row.setPhone(phone);
        row.setCustomer(customer);
        if (row.getId() == null || request.password() != null && !request.password().isEmpty()) {
            if (request.password() == null || request.password().length() < 6
                    || request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
                throw new InvalidFieldException("password",
                        "گذرواژه باید حداقل شش نویسه و حداکثر ۷۲ بایت باشد.");
            }
            row.setPassword(passwords.encode(request.password()));
        }
        return mapper.toDto(repository.saveAndFlush(row));
    }

    @Override
    public void delete(AuthUser caller, long id) {
        if (caller.id() == id) throw ServiceSupport.conflict("نمی‌توانید حساب کاربری خود را حذف کنید.");
        var row = ServiceSupport.get(repository, id);
        if (tickets.existsByCreatedByIdOrAssigneeId(id, id)) {
            throw ServiceSupport.conflict("این کاربر تیکت ثبت کرده یا تیکتی به او ارجاع شده است.");
        }
        if (ticketComments.existsByAuthorId(id)) throw ServiceSupport.conflict("این کاربر در تیکت‌ها پیام ثبت کرده است.");
        repository.delete(row);
        repository.flush();
    }
}
