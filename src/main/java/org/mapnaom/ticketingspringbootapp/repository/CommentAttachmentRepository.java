package org.mapnaom.ticketingspringbootapp.repository;

import java.util.UUID;
import org.mapnaom.ticketingspringbootapp.storage.AttachmentStorage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.ticket.AttachmentDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.AttachmentDownload;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.multipart.MultipartFile;

@Repository
@RequiredArgsConstructor
public class CommentAttachmentRepository {
    private final JdbcTemplate jdbc;
    private final AttachmentStorage storage;

    public AttachmentDto save(long commentId, String name, MultipartFile file) {
        // Reconciliation takes the exclusive counterpart before listing unreferenced files.
        jdbc.execute("select pg_advisory_xact_lock_shared(61012001)");
        UUID key = storage.store(file);
        Long id = jdbc.queryForObject("""
                insert into comment_attachments(comment_id, file_name, storage_key, file_size)
                values (?, ?, ?, ?) returning id
                """, Long.class, commentId, name, key, file.getSize());
        return new AttachmentDto(id, name, file.getSize());
    }

    public Map<Long, List<AttachmentDto>> list(long ticketId, boolean includeInternal) {
        Map<Long, List<AttachmentDto>> byComment = new HashMap<>();
        jdbc.query("""
                select a.comment_id, a.id, a.file_name, a.file_size as size
                from comment_attachments a join ticket_comments c on c.id = a.comment_id
                where c.ticket_id = ? and (not c.internal or ?) order by a.id
                """, row -> {
                    byComment.computeIfAbsent(row.getLong("comment_id"), key -> new ArrayList<>())
                            .add(new AttachmentDto(row.getLong("id"), row.getString("file_name"), row.getLong("size")));
                }, ticketId, includeInternal);
        return byComment;
    }

    public Optional<AttachmentDownload> download(long ticketId, long attachmentId, boolean includeInternal) {
        return jdbc.query("""
                select a.file_name, a.storage_key from comment_attachments a join ticket_comments c on c.id = a.comment_id
                where c.ticket_id = ? and a.id = ? and (not c.internal or ?)
                """, (row, index) -> {
                    String name = row.getString("file_name");
                    return storage.load(row.getObject("storage_key", UUID.class))
                            .map(resource -> new AttachmentDownload(name, resource));
                }, ticketId, attachmentId, includeInternal).stream().findFirst().flatMap(result -> result);
    }
}
