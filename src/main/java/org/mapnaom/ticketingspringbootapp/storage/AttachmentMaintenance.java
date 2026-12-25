package org.mapnaom.ticketingspringbootapp.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.mapnaom.ticketingspringbootapp.config.StoragePaths;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@EnableScheduling
@Slf4j
public class AttachmentMaintenance implements ApplicationRunner {
    private final Path directory;
    private final JdbcTemplate db;
    private final String mode;

    public AttachmentMaintenance(StoragePaths paths, JdbcTemplate db,
                                 @Value("${app.attachment-reconciliation:off}") String mode) {
        this.directory = paths.attachments();
        this.db = db;
        this.mode = mode;
    }

    @Scheduled(fixedDelayString = "${app.attachment-retry-ms:60000}", initialDelayString = "${app.attachment-retry-ms:60000}")
    @Transactional
    public void drain() {
        var keys = db.queryForList("""
                SELECT storage_key FROM pending_attachment_deletions
                WHERE attempts < 5 AND next_attempt <= now()
                ORDER BY next_attempt LIMIT 100 FOR UPDATE SKIP LOCKED
                """, UUID.class);
        if (keys.isEmpty()) return;
        // Prevent even direct SQL from reusing a key between the reference check and deletion.
        db.execute("LOCK TABLE comment_attachments IN SHARE MODE");
        for (UUID key : keys) {
            try {
                if (!referenced(key)) Files.deleteIfExists(directory.resolve(key.toString()));
                db.update("DELETE FROM pending_attachment_deletions WHERE storage_key=?", key);
            } catch (IOException | SecurityException ex) {
                db.update("""
                        UPDATE pending_attachment_deletions SET attempts=attempts+1,
                            next_attempt=now() + interval '1 minute' * (attempts+1) WHERE storage_key=?
                        """, key);
                log.warn("Failed to remove attachment {} ({})", key, ex.getClass().getSimpleName());
            }
        }
    }

    private boolean referenced(UUID key) {
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT FROM comment_attachments WHERE storage_key=?)", Boolean.class, key));
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        if ("off".equals(mode)) return;
        if (!"report".equals(mode) && !"queue".equals(mode)) throw new IllegalArgumentException("Invalid reconciliation mode");
        db.execute("SELECT pg_advisory_xact_lock(61012001)");
        db.query("SELECT id, storage_key, file_size FROM comment_attachments", row -> {
            UUID key = row.getObject("storage_key", UUID.class);
            if (key == null || !matches(directory.resolve(key.toString()), row.getLong("file_size"))) {
                log.warn("Missing, unreadable or size-mismatched attachment id={}", row.getLong("id"));
            }
        });
        if (Files.notExists(directory)) return;
        try (var files = Files.list(directory)) {
            for (var file : files.toList()) {
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
                String name = file.getFileName().toString();
                UUID key;
                try {
                    key = UUID.fromString(name);
                } catch (IllegalArgumentException ignored) {
                    continue;
                }
                if (!key.toString().equals(name) || referenced(key)) continue;
                log.warn("Unreferenced attachment {} (mode={})", key, mode);
                if ("queue".equals(mode)) {
                    db.update("INSERT INTO pending_attachment_deletions(storage_key) VALUES (?) ON CONFLICT DO NOTHING", key);
                }
            }
        }
    }

    private boolean matches(Path file, long expected) {
        try {
            return Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.isReadable(file)
                    && Files.size(file) == expected;
        } catch (IOException ex) {
            return false;
        }
    }
}
