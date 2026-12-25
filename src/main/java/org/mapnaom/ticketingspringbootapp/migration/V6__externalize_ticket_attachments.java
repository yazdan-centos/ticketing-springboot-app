package org.mapnaom.ticketingspringbootapp.migration;

import java.util.UUID;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.mapnaom.ticketingspringbootapp.storage.AttachmentStorage;
import org.springframework.stereotype.Component;

@Component
public class V6__externalize_ticket_attachments extends BaseJavaMigration {
    private final AttachmentStorage storage;

    public V6__externalize_ticket_attachments(AttachmentStorage storage) {
        this.storage = storage;
    }

    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        try (var ddl = connection.createStatement()) {
            ddl.execute("ALTER TABLE comment_attachments ADD COLUMN storage_key uuid UNIQUE, ADD COLUMN file_size bigint");
            try (var read = connection.prepareStatement("SELECT id, content FROM comment_attachments");
                 var update = connection.prepareStatement("""
                         UPDATE comment_attachments SET storage_key = ?, file_size = octet_length(content)
                         WHERE id = ?
                         """)) {
                read.setFetchSize(1);
                try (var rows = read.executeQuery()) {
                    while (rows.next()) {
                        UUID key = UUID.randomUUID();
                        try (var input = rows.getBinaryStream("content")) {
                            storage.write(key, input);
                        }
                        update.setObject(1, key);
                        update.setLong(2, rows.getLong("id"));
                        update.executeUpdate();
                    }
                }
            }
            ddl.execute("""
                    ALTER TABLE comment_attachments ALTER COLUMN storage_key SET NOT NULL,
                    ALTER COLUMN file_size SET NOT NULL, DROP COLUMN content
                    """);
        }
    }
}
