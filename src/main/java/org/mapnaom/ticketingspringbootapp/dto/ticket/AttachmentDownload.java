package org.mapnaom.ticketingspringbootapp.dto.ticket;

import org.springframework.core.io.FileSystemResource;

public record AttachmentDownload(String fileName, FileSystemResource content) {}
