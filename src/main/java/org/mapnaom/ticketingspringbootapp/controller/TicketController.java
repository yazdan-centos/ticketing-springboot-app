package org.mapnaom.ticketingspringbootapp.controller;

import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import jakarta.validation.Valid;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestPart;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.ticket.*;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {
    private final TicketService service;

    @GetMapping
    @PreAuthorize("hasAuthority('tickets.view')")
    public PageResponse<TicketDto> list(@AuthenticationPrincipal AuthUser caller, @RequestParam Map<String, String> query) {
        return service.list(caller, query);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.view')")
    public TicketDetail get(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.get(caller, id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('tickets.create')")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketDetail create(@AuthenticationPrincipal AuthUser caller, @Valid @RequestBody TicketRequest request) {
        return service.create(caller, request);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('tickets.create')")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketDetail createWithFiles(@AuthenticationPrincipal AuthUser caller,
            @Valid @RequestPart("ticket") TicketRequest request, @RequestPart("files") List<MultipartFile> files) {
        return service.create(caller, request, files);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.edit')")
    public TicketDetail update(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody TicketRequest request) {
        return service.update(caller, id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.delete')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        service.delete(caller, id);
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAuthority('tickets.changeStatus')")
    public TicketDetail resolve(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.resolve(caller, id);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAuthority('tickets.changeStatus')")
    public TicketDetail close(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.close(caller, id);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAuthority('tickets.assign')")
    public TicketDetail assign(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody AssignRequest request) {
        return service.assign(caller, id, request);
    }

    @PostMapping(value = "/{id}/comments", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('tickets.comment') and (!#request.internal() or hasAuthority('tickets.internalNotes'))")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketCommentDto addComment(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody CommentRequest request) {
        return service.addComment(caller, id, request, List.of());
    }

    @PostMapping(value = "/{id}/comments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('tickets.comment')")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketCommentDto addCommentWithFiles(@AuthenticationPrincipal AuthUser caller, @PathVariable long id,
            @Valid @RequestPart("comment") CommentRequest request, @RequestPart("files") List<MultipartFile> files) {
        return service.addComment(caller, id, request, files);
    }

    @GetMapping("/{id}/attachments/{attachmentId}/download")
    @PreAuthorize("hasAuthority('tickets.view')")
    public ResponseEntity<FileSystemResource> download(@AuthenticationPrincipal AuthUser caller, @PathVariable long id,
                                           @PathVariable long attachmentId) {
        AttachmentDownload file = service.download(caller, id, attachmentId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }
}
