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
import org.mapnaom.ticketingspringbootapp.config.StoragePaths;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.mapnaom.ticketingspringbootapp.service.BusinessException;
import org.mapnaom.ticketingspringbootapp.service.InvalidFieldException;
import org.springframework.web.server.ResponseStatusException;

@Component
@Slf4j
class ContractScanStorage {
    private static final int LIMIT = 10 * 1024 * 1024;
    private final Path directory;

    ContractScanStorage(StoragePaths paths) {
        this.directory = paths.scans();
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
        if (scan.getSize() > LIMIT) {
            throw new BusinessException(HttpStatus.CONTENT_TOO_LARGE, "حجم اسکن قرارداد بیش از ۱۰ مگابایت است.");
        }
        if (scan.isEmpty()) {
            throw new InvalidFieldException("scan", "فایل اسکن قرارداد خالی است.");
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
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot store scan", failure);
        }
    }

    private String validate(MultipartFile scan, byte[] bytes) {
        String name = String.valueOf(scan.getOriginalFilename()).toLowerCase(Locale.ROOT);
        String mime = scan.getContentType();
        boolean unspecified = mime == null || mime.equals("application/octet-stream");
        if (name.endsWith(".pdf") && (unspecified || "application/pdf".equalsIgnoreCase(mime))
                && bytes.length >= 10 && new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")
                && new String(bytes, Math.max(0, bytes.length - 1024), Math.min(1024, bytes.length),
                        StandardCharsets.US_ASCII).contains("%%EOF") && validPdf(bytes)) return ".pdf";
        if (name.endsWith(".jpg") && (unspecified || "image/jpeg".equalsIgnoreCase(mime))
                && bytes.length >= 5 && bytes[0] == -1 && bytes[1] == (byte) 0xd8 && bytes[2] == -1
                && bytes[bytes.length - 2] == -1 && bytes[bytes.length - 1] == (byte) 0xd9 && validJpeg(bytes)) return ".jpg";
        throw new InvalidFieldException("scan", "اسکن قرارداد باید یک فایل معتبر پی‌دی‌اف یا جی‌پی‌جی باشد.");
    }

    private boolean validPdf(byte[] bytes) {
        try (var source = new org.apache.pdfbox.io.RandomAccessReadBuffer(bytes)) {
            var parser = new org.apache.pdfbox.pdfparser.PDFParser(source);
            try (var document = parser.parse(false)) {
                int count = document.getNumberOfPages();
                if (count < 1 || count > 1000) return false;
                int visited = 0;
                long remaining = 64L * 1024 * 1024;
                byte[] buffer = new byte[8192];
                for (var page : document.getPages()) {
                    if (++visited > count) return false;
                    try (var contents = page.getContents()) {
                        int n;
                        while ((n = contents.read(buffer)) != -1) {
                            if ((remaining -= n) < 0) return false;
                        }
                    }
                }
                return visited == count;
            }
        } catch (IOException | RuntimeException invalid) {
            return false;
        }
    }

    private boolean validJpeg(byte[] bytes) {
        var reader = javax.imageio.ImageIO.getImageReadersByFormatName("JPEG").next();
        try (var input = new javax.imageio.stream.MemoryCacheImageInputStream(new java.io.ByteArrayInputStream(bytes))) {
            reader.setInput(input, true, true);
            reader.addIIOReadWarningListener((source, warning) -> {
                throw new IllegalArgumentException("Damaged JPEG");
            });
            return (long) reader.getWidth(0) * reader.getHeight(0) <= 25_000_000 && reader.read(0) != null;
        } catch (IOException | RuntimeException invalid) {
            return false;
        } finally {
            reader.dispose();
        }
    }

    private void remove(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException failure) {
            log.warn("Cannot remove uncommitted scan {}", file, failure);
        }
    }
}
