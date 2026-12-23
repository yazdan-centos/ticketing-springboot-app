package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.Valid;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractDto;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractRequest;
import org.mapnaom.ticketingspringbootapp.service.ContractService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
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
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {
    private final ContractService service;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('contracts.view', 'tickets.create')")
    public PageResponse<ContractDto> list(@AuthenticationPrincipal AuthUser caller, @RequestParam Map<String, String> query) {
        return service.list(caller, query);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('contracts.view')")
    public ContractDto get(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.get(caller, id);
    }

    @GetMapping("/{id}/scan/download")
    @PreAuthorize("hasAnyAuthority('contracts.create', 'contracts.edit', 'contracts.delete')")
    public ResponseEntity<Resource> downloadScan(@PathVariable long id) {
        var file = service.downloadScan(id);
        String filename = file.getFilename();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(filename.endsWith(".pdf") ? MediaType.APPLICATION_PDF : MediaType.IMAGE_JPEG)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(file);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('contracts.create')")
    @ResponseStatus(HttpStatus.CREATED)
    public ContractDto create(@AuthenticationPrincipal AuthUser caller, @Valid @RequestBody ContractRequest request) {
        return service.create(caller, request, null);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('contracts.edit')")
    public ContractDto update(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody ContractRequest request) {
        return service.update(caller, id, request, null);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('contracts.create')")
    @ResponseStatus(HttpStatus.CREATED)
    public ContractDto createWithScan(@AuthenticationPrincipal AuthUser caller,
            @Valid @RequestPart("contract") ContractRequest request, @RequestPart("scan") MultipartFile scan) {
        return service.create(caller, request, scan);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('contracts.edit')")
    public ContractDto updateWithScan(@AuthenticationPrincipal AuthUser caller, @PathVariable long id,
            @Valid @RequestPart("contract") ContractRequest request, @RequestPart("scan") MultipartFile scan) {
        return service.update(caller, id, request, scan);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('contracts.delete')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        service.delete(caller, id);
    }
}
