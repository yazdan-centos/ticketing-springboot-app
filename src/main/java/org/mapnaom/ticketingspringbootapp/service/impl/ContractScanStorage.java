package org.mapnaom.ticketingspringbootapp.service.impl;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.mapnaom.ticketingspringbootapp.entity.Contract;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
@Slf4j
class ContractScanStorage {
    private static final int LIMIT = 10 * 1024 * 1024;
    private final Path directory;

    ContractScanStorage(@Value("${app.contract-scan-dir}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    FileSystemResource load(String filename) {
        if (filename == null || !filename.matches("contract_[\\p{L}\\p{N}_-]+\\.(pdf|jpg)")) {
            throw ServiceSupport.missing();
        }
        Path file = directory.resolve(filename);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(file)) {
            throw ServiceSupport.missing();
        }
        return new FileSystemResource(file);
    }

    String store(Contract contract, MultipartFile scan) {
        if (scan.isEmpty() || scan.getSize() > LIMIT) {
            throw ServiceSupport.invalid("اسکن نباید خالی یا بیشتر از ۱۰ مگابایت باشد.");
        }
        try {
            byte[] bytes = scan.getBytes();
            String extension = validate(scan, bytes);
            String code = contract.getCode().replaceAll("[^\\p{L}\\p{N}_-]+", "-");
            String filename = "contract_" + code + "_id-" + contract.getId()
                    + "_customer-" + contract.getCustomer().getId() + "_" + contract.getStartDate()
                    + "_" + contract.getEndDate() + "_" + Instant.now().toEpochMilli()
                    + "_" + UUID.randomUUID() + extension;
            Files.createDirectories(directory);
            Path file = directory.resolve(filename);
            Files.createFile(file);
            try {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) remove(file);
                    }
                });
                Files.write(file, bytes);
            } catch (IOException | RuntimeException failure) {
                remove(file);
                throw failure;
            }
            return filename;
        } catch (IOException failure) {
            log.error("Cannot store scan for contract {}", contract.getId(), failure);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "ذخیره اسکن قرارداد انجام نشد.");
        }
    }

    private String validate(MultipartFile scan, byte[] bytes) {
        String name = String.valueOf(scan.getOriginalFilename()).toLowerCase(Locale.ROOT);
        String mime = scan.getContentType();
        boolean unspecified = mime == null || mime.equals("application/octet-stream");
        if (name.endsWith(".pdf") && (unspecified || "application/pdf".equalsIgnoreCase(mime))
                && bytes.length >= 10 && new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")
                && new String(bytes, Math.max(0, bytes.length - 1024), Math.min(1024, bytes.length),
                        StandardCharsets.US_ASCII).contains("%%EOF")) return ".pdf";
        if (name.endsWith(".jpg") && (unspecified || "image/jpeg".equalsIgnoreCase(mime))
                && bytes.length >= 5 && bytes[0] == -1 && bytes[1] == (byte) 0xd8 && bytes[2] == -1
                && bytes[bytes.length - 2] == -1 && bytes[bytes.length - 1] == (byte) 0xd9) return ".jpg";
        throw ServiceSupport.invalid("اسکن قرارداد باید فایل PDF یا JPG معتبر باشد.");
    }

    private void remove(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException failure) {
            log.warn("Cannot remove uncommitted scan {}", file, failure);
        }
    }
}
