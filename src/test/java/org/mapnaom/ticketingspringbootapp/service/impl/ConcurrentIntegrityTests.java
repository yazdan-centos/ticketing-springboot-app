package org.mapnaom.ticketingspringbootapp.service.impl;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.auth.LoginRequest;
import org.mapnaom.ticketingspringbootapp.dto.category.CategoryRequest;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerRequest;
import org.mapnaom.ticketingspringbootapp.dto.permission.*;
import org.mapnaom.ticketingspringbootapp.dto.ticket.*;
import org.mapnaom.ticketingspringbootapp.dto.user.UserRequest;
import org.mapnaom.ticketingspringbootapp.enums.*;
import org.mapnaom.ticketingspringbootapp.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"ticketing.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "ticketing.seed.enabled=false",
        "app.storage-config=target/test-classes/test-storage.xml"})
class ConcurrentIntegrityTests {
    @Autowired JdbcTemplate db;
    @Autowired UserService users;
    @Autowired CustomerService customers;
    @Autowired CategoryService categories;
    @Autowired TicketService tickets;
    @Autowired PermissionService permissions;
    @Autowired AuthService auth;
    @Autowired PlatformTransactionManager transactions;
    private final String tag = "test" + UUID.randomUUID().toString().substring(0, 12);
    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    @AfterEach
    void cleanup() throws Exception {
        pool.shutdownNow();
        assertTrue(pool.awaitTermination(15, TimeUnit.SECONDS));
        db.update("DELETE FROM tickets WHERE title=?", tag);
        db.update("DELETE FROM user_permission_overrides WHERE user_id IN (SELECT id FROM users WHERE username LIKE ?)", tag + "%");
        db.update("DELETE FROM users WHERE username LIKE ?", tag + "%");
        db.update("DELETE FROM categories WHERE name LIKE ?", tag + "%");
        db.update("DELETE FROM customers WHERE name LIKE ?", tag + "%");
    }

    private UserRequest account(String name, String email, String password, Long version) {
        return new UserRequest(tag + name, tag + name, tag + email + "@test.local", null,
                Role.EXPERT, true, null, password, version);
    }

    @Autowired org.mapnaom.ticketingspringbootapp.config.StoragePaths paths;
    @Autowired org.mapnaom.ticketingspringbootapp.storage.AttachmentMaintenance maintenance;

    @Test
    void bulkRollbackAndDurableDeletion() throws Exception {
        var category = categories.create(null, new CategoryRequest(tag, null, true, null));
        var customer = customers.create(null, client("client", null));
        var staff = users.create(null, account("staff", "staff", "original", null));
        var caller = new AuthUser(staff.id(), tag, tag, Role.EXPERT, null, List.of());
        var ticket = tickets.create(caller, new TicketRequest(tag, tag, TicketPriority.LOW, category.id(), customer.id(), null, -1L));
        var file = new org.springframework.mock.web.MockMultipartFile("files", "test.bin", null, new byte[]{1, 2});
        var invalid = new org.springframework.mock.web.MockMultipartFile("files", "../", null, new byte[0]);
        var comment = new CommentRequest("body", false);
        java.nio.file.Files.createDirectories(paths.attachments());
        long before;
        try (var files = java.nio.file.Files.list(paths.attachments())) { before = files.count(); }
        assertThrows(ResponseStatusException.class, () -> tickets.addComment(caller, ticket.id(), comment, List.of(file, invalid)));
        assertTrue(tickets.get(caller, ticket.id()).comments().isEmpty());
        try (var files = java.nio.file.Files.list(paths.attachments())) { assertEquals(before, files.count()); }
        var saved = tickets.addComment(caller, ticket.id(), comment, List.of(file));
        UUID key = db.queryForObject("SELECT storage_key FROM comment_attachments WHERE comment_id=?", UUID.class, saved.id());
        var path = paths.attachments().resolve(key.toString());
        db.update("INSERT INTO pending_attachment_deletions(storage_key) VALUES (?)", key);
        maintenance.drain();
        assertTrue(java.nio.file.Files.exists(path));
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            tickets.delete(caller, ticket.id());
            tx.setRollbackOnly();
        });
        assertTrue(java.nio.file.Files.exists(path));
        tickets.delete(caller, ticket.id());
        java.nio.file.Files.delete(path);
        java.nio.file.Files.createDirectory(path);
        var child = java.nio.file.Files.createFile(path.resolve("block"));
        try {
            maintenance.drain();
            assertEquals(1, db.queryForObject("SELECT attempts FROM pending_attachment_deletions WHERE storage_key=?", Integer.class, key));
        } finally {
            java.nio.file.Files.deleteIfExists(child);
            java.nio.file.Files.deleteIfExists(path);
        }
        db.update("UPDATE pending_attachment_deletions SET next_attempt=now() WHERE storage_key=?", key);
        maintenance.drain();
        assertEquals(0, db.queryForObject("SELECT count(*) FROM pending_attachment_deletions WHERE storage_key=?", Integer.class, key));
    }

    @Test
    void createsTicketAndFilesTogether() throws Exception {
        var category = categories.create(null, new CategoryRequest(tag, null, true, null));
        var customer = customers.create(null, client("client", null));
        var staff = users.create(null, account("staff", "staff", "original", null));
        var caller = new AuthUser(staff.id(), tag, tag, Role.EXPERT, null, List.of());
        var request = new TicketRequest(tag, tag, TicketPriority.LOW, category.id(), customer.id(), null, null);
        var file = new org.springframework.mock.web.MockMultipartFile("files", "test.bin", null, new byte[]{1, 2});
        var invalid = new org.springframework.mock.web.MockMultipartFile("files", "../", null, new byte[0]);

        assertThrows(ResponseStatusException.class, () -> tickets.create(caller, request, List.of(file, invalid)));
        assertEquals(0, db.queryForObject("SELECT count(*) FROM tickets WHERE title=?", Integer.class, tag));

        var created = tickets.create(caller, request, List.of(file));
        assertEquals(1, created.comments().size());
        assertFalse(created.comments().get(0).internal());
        assertEquals("test.bin", created.comments().get(0).attachments().get(0).fileName());
        tickets.delete(caller, created.id());
        maintenance.drain();
    }

    private void race(Runnable first, Runnable second) throws Exception {
        var gate = new CyclicBarrier(2);
        var results = List.of(first, second).stream().map(action -> pool.submit(() -> {
            gate.await(10, TimeUnit.SECONDS);
            try {
                action.run();
                return 1;
            } catch (DuplicateFieldException | OptimisticLockingFailureException | DataIntegrityViolationException conflict) {
                return 0;
            }
        })).toList();
        assertEquals(1, results.get(0).get(20, TimeUnit.SECONDS) + results.get(1).get(20, TimeUnit.SECONDS));
    }

    @Test
    void concurrentUniqueKeys() throws Exception {
        race(() -> users.create(null, account("one", "a", "123456", null)),
                () -> users.create(null, account("ONE", "b", "123456", null)));
        race(() -> users.create(null, account("two", "shared", "123456", null)),
                () -> users.create(null, account("three", "shared", "123456", null)));
        race(() -> categories.create(null, new CategoryRequest(tag, null, true, null)),
                () -> categories.create(null, new CategoryRequest(" " + tag, null, true, null)));
    }

    private CustomerRequest client(String contact, Long version) {
        return new CustomerRequest(tag, contact, "02112345678", "a@test.local", null, true, version);
    }

    @Test
    void concurrentEdits() throws Exception {
        var category = categories.create(null, new CategoryRequest(tag, null, true, null));
        race(() -> categories.update(null, category.id(), new CategoryRequest(tag, "a", true, 0L)),
                () -> categories.update(null, category.id(), new CategoryRequest(tag, "b", true, 0L)));
        var customer = customers.create(null, client("original", null));
        race(() -> customers.update(null, customer.id(), client("first", 0L)),
                () -> customers.update(null, customer.id(), client("second", 0L)));
        var user = users.create(null, account("name", "a", "original", null));
        race(() -> users.update(null, user.id(), account("name", "a", "changed", 0L)),
                () -> users.update(null, user.id(), account("name", "b", "", 0L)));
        var stored = users.get(null, user.id());
        assertEquals(1L, stored.version());
        String password = stored.email().equals(user.email()) ? "changed" : "original";
        users.update(null, user.id(), account("name", "c", null, 1L));
        assertEquals(user.id(), auth.login(new LoginRequest(user.username(), password)).user().id());
    }

    // Hold a real user-row update open until PostgreSQL confirms the second transaction is waiting.
    private void whileChanging(long id, String change, int expected, Runnable action) throws Exception {
        Future<?> waiting = new TransactionTemplate(transactions).execute(tx -> {
            db.update("UPDATE users SET " + change + ", version=version+1 WHERE id=?", id);
            var task = pool.submit(action);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!db.queryForObject("""
                    SELECT EXISTS(SELECT FROM pg_stat_activity
                    WHERE pg_backend_pid() = ANY(pg_blocking_pids(pid)))
                    """, Boolean.class)) {
                if (task.isDone() || System.nanoTime() > deadline) fail("Second transaction did not wait for the user lock");
                java.util.concurrent.locks.LockSupport.parkNanos(20_000_000);
            }
            return task;
        });
        var error = assertThrows(ExecutionException.class, () -> waiting.get(15, TimeUnit.SECONDS));
        assertEquals(expected, assertInstanceOf(ResponseStatusException.class, error.getCause()).getStatusCode().value());
    }

    @Test
    void loginCannotIssueTokenForReplacedOrDisabledIdentity() throws Exception {
        var user = users.create(null, account("login", "user", "original", null));
        var request = new LoginRequest(user.username(), "original");
        whileChanging(user.id(), "active=false", 401, () -> auth.login(request));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> auth.login(request)).getStatusCode().value());
        db.update("UPDATE users SET active=true WHERE id=?", user.id());
        whileChanging(user.id(), "username=username || 'old'", 401, () -> auth.login(request));
        var replacement = users.create(null, account("login", "replacement", "another", null));
        assertNotEquals(user.id(), replacement.id());
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> auth.login(request)).getStatusCode().value());
    }

    @Test
    void eligibilityAndAdminProtectionFollowCommittedRole() throws Exception {
        var category = categories.create(null, new CategoryRequest(tag, null, true, null));
        var customer = customers.create(null, client("client", null));
        var staff = users.create(null, account("staff", "staff", "original", null));
        var caller = new AuthUser(staff.id(), tag, tag, Role.EXPERT, null, List.of(PermissionKey.TICKETS_ASSIGN));
        var ticket = tickets.create(caller, new TicketRequest(tag, tag, TicketPriority.LOW, category.id(), customer.id(), null, null));
        assertEquals(ticket.createdAt(), ticket.updatedAt());
        whileChanging(staff.id(), "active=false", 400, () -> tickets.assign(caller, ticket.id(), new AssignRequest(staff.id())));
        assertNull(tickets.get(caller, ticket.id()).assigneeId());
        whileChanging(staff.id(), "role='ADMIN', active=true", 400, () -> permissions.updateUser(caller, staff.id(),
                new UpdateUserPermissionsRequest(null, List.of("permissions.view"))));
        assertTrue(permissions.getUser(null, staff.id()).effective().contains(PermissionKey.PERMISSIONS_VIEW));
    }
}
