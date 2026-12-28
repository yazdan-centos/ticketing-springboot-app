package org.mapnaom.ticketingspringbootapp.migration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"ticketing.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "ticketing.seed.enabled=false",
        "app.storage-config=target/test-classes/test-storage.xml"})
class IntegrityMigrationTests {
    @Test
    void upgradeAndConstraintEnforcement(@Autowired DataSource source,
                                         @Autowired V6__externalize_ticket_attachments files) throws Exception {
        String schema = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        var config = Flyway.configure().dataSource(source).schemas(schema).javaMigrations(files);
        try (var connection = source.getConnection(); var sql = connection.createStatement()) {
            config.target("6").load().migrate();
            connection.setSchema(schema);
            try {
                sql.execute("INSERT INTO users(username,password,full_name,email,role,active,created_at) VALUES ('old','x','Old','old@test','CUSTOMER',true,now())");
                String preflight = Files.readString(Path.of("docs/integrity-preflight.sql"));
                try (var rows = sql.executeQuery(preflight)) {
                    assertTrue(rows.next());
                    assertEquals("users.role_customer", rows.getString(1));
                }
                sql.execute("UPDATE users SET role='EXPERT'");
                sql.execute("INSERT INTO customers(name,contact_name,phone,email,active,created_at) SELECT 'client','c','1','x',true,now() FROM generate_series(1,2)");
                sql.execute("INSERT INTO categories(name,active) VALUES ('support',true)");
                sql.execute("""
                        INSERT INTO contracts(code,title,customer_id,start_date,end_date,sla,status,created_at)
                        VALUES ('A','contract',1,current_date,current_date,'BASIC','ACTIVE',now())
                        """);
                sql.execute("""
                        INSERT INTO tickets(code,title,description,status,priority,category_id,customer_id,contract_id,created_by_id,created_at,updated_at)
                        VALUES ('T','title','test','OPEN','LOW',1,1,1,1,now(),now())
                        """);
                sql.execute("""
                        INSERT INTO tickets(code,title,description,status,priority,category_id,customer_id,created_by_id,created_at,updated_at)
                        VALUES ('T2','title','test','WAITING_CUSTOMER','LOW',1,1,1,now(),now())
                        """);
                sql.execute("""
                        INSERT INTO ticket_comments(ticket_id,author_id,author_name,author_role,body,internal,created_at)
                        VALUES (1,1,'Old','EXPERT','test',false,now())
                        """);
                sql.execute("INSERT INTO comment_attachments(comment_id,file_name,storage_key,file_size) VALUES (1,'test',gen_random_uuid(),0)");
                assertFalse(sql.executeQuery(preflight).next());
                config.target("13").load().migrate();
                assertTrue(sql.executeQuery("SELECT 1 FROM users WHERE username='old' AND version=0").next());
                try (var rows = sql.executeQuery("SELECT status, resolved_at FROM tickets WHERE code='T2'")) {
                    assertTrue(rows.next());
                    assertEquals("IN_PROGRESS", rows.getString(1));
                    assertNull(rows.getObject(2));
                }
                var keys = new java.util.HashSet<String>();
                try (var rows = sql.executeQuery("SELECT permission_key FROM permission_catalogue")) {
                    while (rows.next()) keys.add(rows.getString(1));
                }
                assertEquals(Arrays.stream(PermissionKey.values()).map(PermissionKey::authority)
                        .collect(java.util.stream.Collectors.toSet()), keys);
                for (String invalid : new String[]{
                        "UPDATE users SET role='INVALID'", "UPDATE users SET role='CUSTOMER'",
                        "UPDATE users SET customer_id=1", "UPDATE contracts SET end_date=start_date-1",
                        "UPDATE contracts SET status='x'", "UPDATE contracts SET sla='x'",
                        "UPDATE contracts SET customer_id=2", "DELETE FROM contracts",
                        "UPDATE tickets SET customer_id=2", "UPDATE tickets SET status='x'",
                        "UPDATE tickets SET priority='x'", "UPDATE tickets SET updated_at=created_at-interval '1 second'",
                        "UPDATE ticket_comments SET author_role='x'", "UPDATE comment_attachments SET file_size=-1",
                        "UPDATE comment_attachments SET file_size=10485761",
                        "INSERT INTO role_permissions(role,permission_key) VALUES ('ADMIN','bogus')",
                        "INSERT INTO role_permissions(role,permission_key) VALUES ('bogus','users.view')",
                        "INSERT INTO user_permission_overrides(user_id,permission_key,type) VALUES (1,'bogus','GRANTED')",
                        "INSERT INTO user_permission_overrides(user_id,permission_key,type) VALUES (1,'users.view','bogus')"}) {
                    SQLException failure = assertThrows(SQLException.class, () -> sql.execute(invalid), invalid);
                    assertTrue(java.util.Set.of("23514", "23503").contains(failure.getSQLState()), invalid);
                }
                sql.execute("UPDATE tickets SET contract_id=NULL, customer_id=2");
                sql.execute("DELETE FROM ticket_comments");
                assertTrue(sql.executeQuery("SELECT 1 FROM pending_attachment_deletions").next());
            } finally {
                connection.setSchema("public");
                sql.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
