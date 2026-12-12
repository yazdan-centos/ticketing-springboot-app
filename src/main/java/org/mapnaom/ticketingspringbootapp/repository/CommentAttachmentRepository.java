package org.mapnaom.ticketingspringbootapp.repository;

import java.io.IOException;
import java.io.UncheckedIOException;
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

    public AttachmentDto save(long commentId, String name, MultipartFile file) {
        try {
            Long id = jdbc.queryForObject("""
                    insert into comment_attachments(comment_id, file_name, content)
                    values (?, ?, ?) returning id
                    """, Long.class, commentId, name, file.getBytes());
            return new AttachmentDto(id, name, file.getSize());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public Map<Long, List<AttachmentDto>> list(long ticketId, boolean includeInternal) {
        Map<Long, List<AttachmentDto>> byComment = new HashMap<>();
        jdbc.query("""
                select a.comment_id, a.id, a.file_name, octet_length(a.content) as size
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
                select a.file_name, a.content from comment_attachments a join ticket_comments c on c.id = a.comment_id
                where c.ticket_id = ? and a.id = ? and (not c.internal or ?)
                """, (row, index) -> new AttachmentDownload(row.getString("file_name"), row.getBytes("content")),
                ticketId, attachmentId, includeInternal).stream().findFirst();
    }
}
