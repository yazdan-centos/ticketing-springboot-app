package org.mapnaom.ticketingspringbootapp;

import java.nio.file.Files;
import java.util.UUID;
import org.mapnaom.ticketingspringbootapp.config.StoragePaths;
import org.mapnaom.ticketingspringbootapp.migration.V6__externalize_ticket_attachments;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.datasource.DataSourceUtils;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import java.util.Arrays;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"ticketing.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "ticketing.seed.enabled=false",
        "app.storage-config=target/test-classes/test-storage.xml"})
@Transactional
class TicketingSpringbootAppApplicationTests {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate db;
    @Autowired jakarta.persistence.EntityManager entities;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    private MockMvc api;

    @BeforeEach
    void setup() {
        for (long id : new long[]{1, 2, 11}) {
            db.update("INSERT INTO customers (id,name,contact_name,phone,email,active,created_at) VALUES (?, 'Customer', 'Contact', '02112345678', 'customer@test.local', true, now())", id);
        }
        db.update("INSERT INTO categories (id,name,active) VALUES (1,'Support',true)");
        for (String key : new String[]{"tickets.view", "tickets.create"}) {
            db.update("INSERT INTO role_permissions(role,permission_key) VALUES ('CUSTOMER',?)", key);
        }
        for (var key : org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey.values()) {
            db.update("INSERT INTO role_permissions(role,permission_key) VALUES ('ADMIN',?)", key.authority());
        }
        api = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void categoryUniquenessUsesTheTrimmedNameAndAllowsEditingItsOwner() throws Exception {
        String admin = login("ADMIN", null);
        String category = """
                {"name":" Support ","version":0,"description":null,"active":true}
                """;
        api.perform(put("/api/categories/1").header("Authorization", admin)
                        .contentType("application/json").content(category))
                .andExpect(status().isOk());
        api.perform(post("/api/categories").header("Authorization", admin)
                        .contentType("application/json").content(category))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(result -> org.junit.jupiter.api.Assertions.assertInstanceOf(
                        org.mapnaom.ticketingspringbootapp.service.DuplicateFieldException.class,
                        result.getResolvedException()));
    }

    @Test
    void oversizedCustomerAndUserEmailsFailRequestValidation() throws Exception {
        String admin = login("ADMIN", null);
        String email = "a".repeat(60) + "@" + "b".repeat(36) + ".com";
        String customer = """
                {"name":"Test","contactName":"Contact","phone":"02112345678","email":"%s","address":null,"active":true}
                """.formatted(email);
        String user = """
                {"username":"employee","fullName":"Employee","email":"%s","phone":null,"role":"EXPERT",
                 "active":true,"customerId":null,"password":"password"}
                """.formatted(email);
        api.perform(post("/api/customers").header("Authorization", admin)
                        .contentType("application/json").content(customer))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.email").exists());
        api.perform(post("/api/users").header("Authorization", admin)
                        .contentType("application/json").content(user))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void linkedContractCannotBeMovedOrDeleted() throws Exception {
        String admin = login("ADMIN", null);
        String contract = """
                {"code":"CT-TEST","title":"Support","customerId":%d,"startDate":"2026-01-01",
                 "endDate":"2026-12-31","sla":"BASIC","status":"ACTIVE"}
                """;
        String response = api.perform(post("/api/contracts").header("Authorization", admin)
                        .contentType("application/json").content(contract.formatted(1)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("id").asLong();
        api.perform(post("/api/tickets").header("Authorization", admin).contentType("application/json")
                        .content("""
                                {"title":"Printer","description":"Offline","priority":"LOW","customerId":1,
                                 "categoryId":1,"contractId":%d,"assigneeId":null}
                                """.formatted(id)))
                .andExpect(status().isCreated());
        api.perform(put("/api/contracts/{id}", id).header("Authorization", admin)
                        .contentType("application/json").content(contract.formatted(2)))
                .andExpect(status().isConflict());
        api.perform(delete("/api/contracts/{id}", id).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(result -> org.junit.jupiter.api.Assertions.assertInstanceOf(
                        org.springframework.web.server.ResponseStatusException.class, result.getResolvedException()));
    }

    @Test
    void managerCanSeeActiveAssignmentsGroupedByExpert() throws Exception {
        String path = "/api/dashboard/expert-workloads";
        String manager = login("MANAGER", null);
        for (String key : new String[]{"dashboard.view", "users.view", "tickets.view", "tickets.viewAll"}) {
            db.update("INSERT INTO role_permissions(role,permission_key) VALUES ('MANAGER',?)", key);
        }
        String expert = login("EXPERT", null);
        api.perform(get(path)).andExpect(status().isUnauthorized());
        api.perform(get(path).header("Authorization", expert)).andExpect(status().isForbidden());
        db.update("UPDATE users SET full_name='A', active=false WHERE role='EXPERT'");
        entities.clear();
        login("EXPERT", null);
        for (String status : new String[]{"OPEN", "IN_PROGRESS", "UNASSIGNED", "RESOLVED", "CLOSED"}) {
            db.update("""
                    INSERT INTO tickets(code,title,description,status,priority,category_id,customer_id,
                                        assignee_id,created_by_id,created_at,updated_at)
                    SELECT ?, 'Printer', 'Offline', ?, 'LOW', 1, 1, id, id, now(), now()
                    FROM users WHERE role='EXPERT' AND full_name='A'
                    """, status, status);
        }
        api.perform(get(path).header("Authorization", manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].active").value(false))
                .andExpect(jsonPath("$[0].activeTicketCount").value(3))
                .andExpect(jsonPath("$[0].tickets.length()").value(3))
                .andExpect(jsonPath("$[0].tickets[0].status").value("UNASSIGNED"))
                .andExpect(jsonPath("$[0].tickets[1].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].tickets[2].status").value("OPEN"))
                .andExpect(jsonPath("$[0].tickets[0].description").value("Offline"))
                .andExpect(jsonPath("$[1].activeTicketCount").value(0))
                .andExpect(jsonPath("$[1].tickets").isEmpty());
        db.update("DELETE FROM role_permissions WHERE role='MANAGER' AND permission_key='tickets.viewAll'");
        api.perform(get(path).header("Authorization", manager)).andExpect(status().isForbidden());
    }

    private String login(String role, Long customerId) throws Exception {
        String name = UUID.randomUUID().toString();
        String password = UUID.randomUUID().toString();
        db.update("""
                INSERT INTO users(username,password,full_name,email,role,active,customer_id,created_at)
                VALUES (?, ?, 'Test User', ?, ?, true, ?, now())
                """, name, passwords.encode(password), name + "@example.test", role, customerId);
        String response = api.perform(post("/api/auth/login").contentType("application/json")
                        .content(json.writeValueAsString(java.util.Map.of("username", name, "password", password))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        if ("ADMIN".equals(role)) {
            var expected = Arrays.stream(PermissionKey.values()).map(PermissionKey::authority).toList();
            assertEquals(30, expected.size());
            assertEquals(json.valueToTree(expected), json.readTree(response).get("user").get("permissions"));
        }
        return "Bearer " + json.readTree(response).get("accessToken").asString();
    }

    @Test
    void customerAccessIsRestrictedToVisibleTickets() throws Exception {
        String owner = login("CUSTOMER", 1L);
        String outsider = login("CUSTOMER", 2L);
        String ticket = api.perform(post("/api/tickets").header("Authorization", owner)
                        .contentType("application/json").content("""
                                {"title":"Printer","description":"Offline","priority":"LOW","customerId":2,"categoryId":1,"contractId":null,"assigneeId":null}
                                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.customerId").value(1))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(ticket).get("id").asLong();
        api.perform(get("/api/tickets/{id}", id).header("Authorization", outsider))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        api.perform(get("/api/tickets").header("Authorization", outsider))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
        api.perform(delete("/api/tickets/{id}", id).header("Authorization", owner))
                .andExpect(status().isForbidden());
        assertEquals(1, db.queryForObject("SELECT count(*) FROM tickets WHERE id = ?", Integer.class, id));
    }

    @Test
    void administratorCanCreateAnExpertAndAssignAndResolveATicket() throws Exception {
        String admin = login("ADMIN", null);
        String username = UUID.randomUUID().toString();
        String user = api.perform(post("/api/users").header("Authorization", admin).contentType("application/json")
                        .content(json.writeValueAsString(new org.mapnaom.ticketingspringbootapp.dto.user.UserRequest(username, "Support",
                                "support@example.test", null, org.mapnaom.ticketingspringbootapp.enums.Role.EXPERT, true, null, username, null))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long expertId = json.readTree(user).get("id").asLong();
        String ticket = api.perform(post("/api/tickets").header("Authorization", admin).contentType("application/json")
                        .content("""
                                {"title":"Printer","description":"Offline","priority":"HIGH","customerId":1,"categoryId":1,"contractId":null,"assigneeId":null}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(ticket).get("id").asLong();
        api.perform(post("/api/tickets/{id}/assign", id).header("Authorization", admin).contentType("application/json")
                        .content(json.writeValueAsString(java.util.Map.of("assigneeId", expertId))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        api.perform(post("/api/tickets/{id}/resolve", id).header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assigneeName").value("Support"))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isString());
        api.perform(post("/api/tickets/{id}/close", id).header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
        api.perform(post("/api/tickets/{id}/comments", id).header("Authorization", admin)
                        .contentType("application/json").content("{\"body\":\"late\",\"internal\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("ثبت پیام تیکت انجام نشد، چون این تیکت قبلاً بسته شده است."));
    }

    @Test
    void errorsHaveConsistentShapeAndInactiveAccountsLoseAccess() throws Exception {
        api.perform(get("/api/users")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.path").value("/users"))
                .andExpect(jsonPath("$.message").value("برای مشاهده فهرست کاربران ابتدا وارد سامانه شوید."));
        String token = login("CUSTOMER", 11L);
        api.perform(post("/api/tickets").header("Authorization", token).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString());
        db.update("UPDATE users SET active = false WHERE customer_id = 11");
        entities.clear();
        api.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    private void expertAuthority(String key) {
        db.update("DELETE FROM role_permissions WHERE role = 'EXPERT'");
        db.update("INSERT INTO role_permissions(role, permission_key) VALUES ('EXPERT', ?)", key);
    }

    @Test
    void mutationAuthoritiesAreIndependent() throws Exception {
        String token = login("EXPERT", null);
        for (String module : List.of("users", "customers", "contracts", "categories")) {
            String url = "/api/" + module;
            for (String action : List.of("create", "edit", "delete")) {
                expertAuthority(module + "." + action);
                // Invalid input and missing IDs distinguish authorized requests without changing data.
                api.perform(post(url).header("Authorization", token).contentType("application/json").content("{}"))
                        .andExpect(action.equals("create") ? status().isBadRequest() : status().isForbidden());
                api.perform(put(url + "/999999").header("Authorization", token).contentType("application/json").content("{}"))
                        .andExpect(action.equals("edit") ? status().isBadRequest() : status().isForbidden());
                api.perform(delete(url + "/999999").header("Authorization", token))
                        .andExpect(action.equals("delete") ? status().isNotFound() : status().isForbidden());
            }
        }
    }

    @Test
    void alternativeReadAuthoritiesStillWork() throws Exception {
        String customer = login("CUSTOMER", 1L);
        for (String path : List.of("/categories", "/contracts", "/customers/1")) {
            api.perform(get("/api" + path).header("Authorization", customer)).andExpect(status().isOk());
        }
        api.perform(get("/api/customers/2").header("Authorization", customer)).andExpect(status().isForbidden());
        expertAuthority("tickets.assign");
        api.perform(get("/api/users").header("Authorization", login("EXPERT", null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void permissionReadAndEditAreIndependentAndWritesAreSanitized() throws Exception {
        String token = login("EXPERT", null);
        long id = db.queryForObject("SELECT id FROM users WHERE role='EXPERT'", Long.class);
        String roles = "/api/permissions/roles";
        String user = "/api/permissions/users/" + id;
        expertAuthority("permissions.view");
        for (String path : List.of(roles, user)) {
            api.perform(get(path).header("Authorization", token)).andExpect(status().isOk());
        }
        for (String path : List.of(roles + "/MANAGER", user)) {
            api.perform(put(path).header("Authorization", token).contentType("application/json").content("{}"))
                    .andExpect(status().isForbidden());
        }
        expertAuthority("permissions.edit");
        for (String path : List.of(roles, user)) {
            api.perform(get(path).header("Authorization", token)).andExpect(status().isForbidden());
        }
        String input = """
                ["permissions.delete","bogus","users.manage","permissions.create","users.edit","users.edit"]
                """;
        var expected = List.of("users.edit", "permissions.create", "permissions.delete");
        api.perform(put(roles + "/MANAGER").header("Authorization", token).contentType("application/json")
                        .content("{\"permissions\":" + input + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.permissions").value(org.hamcrest.Matchers.equalTo(expected)));
        api.perform(put(user).header("Authorization", token).contentType("application/json")
                        .content("{\"granted\":" + input + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.granted").value(org.hamcrest.Matchers.equalTo(expected)));
    }

    @Test
    void adminRetainsEachProtectedKey() throws Exception {
        String token = login("ADMIN", null);
        long id = db.queryForObject("SELECT id FROM users WHERE role='ADMIN'", Long.class);
        var all = Arrays.stream(PermissionKey.values()).map(PermissionKey::authority).toList();
        api.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.permissions").value(org.hamcrest.Matchers.equalTo(all)));
        for (String key : all.subList(26, 30)) {
            var remaining = all.stream().filter(k -> !key.equals(k)).toList();
            api.perform(put("/api/permissions/roles/ADMIN").header("Authorization", token)
                            .contentType("application/json").content(json.writeValueAsString(java.util.Map.of("permissions", remaining))))
                    .andExpect(status().isBadRequest());
            api.perform(put("/api/permissions/users/" + id).header("Authorization", token)
                            .contentType("application/json").content(json.writeValueAsString(java.util.Map.of("revoked", List.of(key)))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void migrationExpandsLegacyRowsAndProtectsAdmins() {
        // Recreate the pre-V5 fixture in transaction-local tables, without removing current constraints.
        db.execute("CREATE TEMP TABLE role_permissions (LIKE public.role_permissions INCLUDING ALL) ON COMMIT DROP");
        db.execute("CREATE TEMP TABLE user_permission_overrides (LIKE public.user_permission_overrides INCLUDING ALL) ON COMMIT DROP");
        db.update("INSERT INTO role_permissions(role,permission_key) VALUES ('EXPERT','users.manage'),('EXPERT','users.edit')");
        db.update("""
                INSERT INTO users(id,username,password,full_name,email,role,active,created_at)
                VALUES (101,'a','x','A','a@test','ADMIN',true,now()),(102,'b','x','B','b@test','EXPERT',true,now())
                """);
        db.update("""
                INSERT INTO user_permission_overrides(user_id,permission_key,type) VALUES
                (101,'permissions.manage','REVOKED'),(102,'permissions.manage','REVOKED'),
                (102,'permissions.edit','GRANTED'),(102,'users.manage','GRANTED'),(102,'users.edit','REVOKED')
                """);
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V5__granular_permissions.sql"))
                .execute(db.getDataSource());
        assertEquals(30, db.queryForObject("SELECT count(*) FROM role_permissions WHERE role='ADMIN'", Integer.class));
        assertEquals(List.of("users.create", "users.delete", "users.edit"), db.queryForList(
                "SELECT permission_key FROM role_permissions WHERE role='EXPERT' ORDER BY permission_key", String.class));
        assertEquals(List.of("102:permissions.create:REVOKED", "102:permissions.delete:REVOKED",
                "102:permissions.edit:REVOKED", "102:permissions.view:REVOKED", "102:users.create:GRANTED",
                "102:users.delete:GRANTED", "102:users.edit:REVOKED"), db.queryForList(
                "SELECT user_id || ':' || permission_key || ':' || type FROM user_permission_overrides ORDER BY permission_key",
                String.class));
    }

    @Test
    void malformedWritesNeverReplacePermissionsOrCreateRecords() throws Exception {
        String token = login("ADMIN", null);
        long id = db.queryForObject("SELECT id FROM users WHERE role='ADMIN'", Long.class);
        db.update("INSERT INTO user_permission_overrides(user_id,permission_key,type) VALUES (?,'users.view','REVOKED')", id);
        for (String invalid : List.of("0", "true", "null", "{}", "[]", "1.9")) {
            for (var entry : java.util.Map.of("roles/CUSTOMER", "permissions", "users/" + id, "revoked").entrySet()) {
                api.perform(put("/api/permissions/" + entry.getKey()).header("Authorization", token)
                        .contentType("application/json").content("{\"" + entry.getValue() + "\":[" + invalid + "]}"))
                        .andExpect(status().isBadRequest());
            }
        }
        assertEquals(2, db.queryForObject("SELECT count(*) FROM role_permissions WHERE role='CUSTOMER'", Integer.class));
        assertEquals(1, db.queryForObject("SELECT count(*) FROM user_permission_overrides WHERE user_id=?", Integer.class, id));
        String valid = """
                {"title":"Printer","description":"Offline","priority":"LOW","customerId":1,
                 "categoryId":1,"contractId":null,"assigneeId":null}
                """;
        for (String input : List.of(valid.replace("null}", "1.9}"), valid.replace("\"LOW\"", "2"),
                valid.replace("\"customerId\":1", "\"customerId\":\"1\""), valid.replace("\"Printer\"", "12345"))) {
            api.perform(post("/api/tickets").header("Authorization", token).contentType("application/json").content(input))
                    .andExpect(status().isBadRequest());
        }
        for (String value : List.of("1", "\"true\"", "null")) {
            api.perform(post("/api/categories").header("Authorization", token).contentType("application/json")
                            .content("{\"name\":\"New\",\"description\":null,\"active\":" + value + "}"))
                    .andExpect(status().isBadRequest());
        }
        api.perform(multipart("/api/tickets/1/comments").file(new MockMultipartFile("comment", "", "application/json",
                        "{\"body\":\"note\",\"internal\":\"false\"}".getBytes())).header("Authorization", token))
                .andExpect(status().isBadRequest());
        assertEquals(0, db.queryForObject("SELECT count(*) FROM tickets", Integer.class));
    }

    @Test
    void categoryVersionIsRequiredAndStaleWritesConflict() throws Exception {
        var token = login("ADMIN", null);
        for (int expected : new int[]{400, 200, 409}) {
            String version = expected == 400 ? "" : ",\"version\":0";
            api.perform(put("/api/categories/1").header("Authorization", token).contentType("application/json")
                            .content("{\"name\":\"Edited\",\"description\":null,\"active\":true" + version + "}"))
                    .andExpect(status().is(expected));
        }
        assertEquals(1L, db.queryForObject("SELECT version FROM categories WHERE id=1", Long.class));
    }

    @Test
    void passwordBoundariesAreMeasuredInUtf8() throws Exception {
        var token = login("ADMIN", null);
        for (String password : List.of("", "12345", "a".repeat(73), "ش".repeat(37), "123456", "ش".repeat(36))) {
            var body = new org.mapnaom.ticketingspringbootapp.dto.user.UserRequest("name" + password.length(), "Test",
                    password.length() + "@test.local", null, org.mapnaom.ticketingspringbootapp.enums.Role.EXPERT,
                    true, null, password, null);
            var result = api.perform(post("/api/users").header("Authorization", token).contentType("application/json")
                    .content(json.writeValueAsString(body)));
            if (password.length() == 6 || password.length() == 36) result.andExpect(status().isCreated());
            else result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.password").exists());
        }
    }

    @Test
    void deletionAndRelationshipGuards() throws Exception {
        String admin = login("ADMIN", null);
        long adminId = db.queryForObject("SELECT id FROM users WHERE role='ADMIN'", Long.class);
        api.perform(delete("/api/users/" + adminId).header("Authorization", admin)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("حذف کاربر انجام نشد، چون نمی‌توانید حساب کاربری خود را حذف کنید."));
        String owner = login("CUSTOMER", 1L);
        long ownerId = db.queryForObject("SELECT id FROM users WHERE customer_id=1", Long.class);
        api.perform(delete("/api/customers/1").header("Authorization", admin)).andExpect(status().isConflict());
        api.perform(post("/api/tickets").header("Authorization", owner).contentType("application/json").content("""
                {"title":"Printer","description":"Offline","priority":"LOW","categoryId":1,
                 "customerId":-1,"assigneeId":-1,"contractId":null}
                """)).andExpect(status().isCreated()).andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.assigneeId").isEmpty());
        api.perform(delete("/api/users/" + ownerId).header("Authorization", admin)).andExpect(status().isConflict());
        api.perform(delete("/api/categories/1").header("Authorization", admin)).andExpect(status().isConflict());
        db.update("UPDATE tickets SET customer_id=2");
        api.perform(delete("/api/customers/2").header("Authorization", admin)).andExpect(status().isConflict());
        String contract = """
                {"code":"CT-TEST","title":"Support","customerId":11,"startDate":"2026-01-01",
                 "endDate":"2026-12-31","sla":"BASIC","status":"ACTIVE"}
                """;
        api.perform(post("/api/contracts").header("Authorization", admin).contentType("application/json")
                .content(contract.replace("2026-12", "2025-12"))).andExpect(status().isBadRequest());
        api.perform(post("/api/contracts").header("Authorization", admin).contentType("application/json")
                .content(contract)).andExpect(status().isCreated());
        api.perform(post("/api/contracts").header("Authorization", admin).contentType("application/json")
                .content(contract.replace("CT-TEST", "ct-test"))).andExpect(status().isConflict());
        api.perform(delete("/api/customers/11").header("Authorization", admin)).andExpect(status().isConflict());
    }

    @Test
    void invalidCustomerDataAndDeletedIdentity() throws Exception {
        String admin = login("ADMIN", null);
        String payload = """
                {"name":"client","contactName":"contact","email":"a@test.local","phone":"invalid","active":true,"address":null}
                """;
        for (String invalid : List.of(payload, payload.replace("a@test.local", "bad").replace("invalid", "02112345678"))) {
            api.perform(post("/api/customers").header("Authorization", admin).contentType("application/json")
                    .content(invalid)).andExpect(status().isBadRequest());
        }
        String token = login("EXPERT", null);
        db.update("DELETE FROM users WHERE role='EXPERT'");
        entities.clear();
        api.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void strictScalarTypesAndNullablePermissionLists() throws Exception {
        var token = login("ADMIN", null);
        for (String role : List.of("0", "\"EXPERT\"")) {
            for (String password : List.of("123456", "\"valid-password\"")) {
                if (role.startsWith("\"") && password.startsWith("\"")) continue;
                api.perform(post("/api/users").header("Authorization", token).contentType("application/json")
                                .content("""
                                        {"username":"employee","fullName":"Employee","email":"a@test.local",
                                         "phone":null,"active":true,"customerId":null,"role":%s,"password":%s}
                                        """.formatted(role, password))).andExpect(status().isBadRequest());
            }
        }
        for (String body : List.of("{\"permissions\":null}", "{}")) {
            api.perform(put("/api/permissions/roles/CUSTOMER").header("Authorization", token)
                            .contentType("application/json").content(body))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.permissions").isEmpty());
        }
        api.perform(post("/api/auth/login").contentType("application/json")
                        .content("{\"username\":12345,\"password\":123456}"))
                .andExpect(status().isBadRequest());
        api.perform(post("/api/tickets/1/assign").header("Authorization", token)
                        .contentType("application/json").content("{\"assigneeId\":1.5}"))
                .andExpect(status().isBadRequest());
    }

    @Autowired StoragePaths paths;

    @Test
    void ticketAttachmentUsesDiskAndEnforcesInternalVisibility() throws Exception {
        String admin = login("ADMIN", null);
        String customer = login("CUSTOMER", 1L);
        var ticket = api.perform(post("/api/tickets").header("Authorization", admin)
                        .contentType("application/json").content("""
                                {"title":"Printer","description":"Offline","priority":"LOW","customerId":1,
                                 "categoryId":1,"contractId":null,"assigneeId":null}
                                """)).andExpect(status().isCreated()).andReturn().getResponse();
        long ticketId = json.readTree(ticket.getContentAsString()).get("id").asLong();
        byte[] bytes = {0, 1, -1, 3};
        var comment = new MockMultipartFile("comment", "", "application/json",
                """
                {"body":"Internal note","internal":true}
                """.getBytes());
        var upload = new MockMultipartFile("files", "../note.bin", "application/octet-stream", bytes);
        var response = api.perform(multipart("/api/tickets/{id}/comments", ticketId)
                        .file(comment).file(upload).header("Authorization", admin))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.attachments[0].fileName").value("note.bin"))
                .andExpect(jsonPath("$.attachments[0].size").value(4)).andReturn().getResponse();
        long id = json.readTree(response.getContentAsString()).get("attachments").get(0).get("id").asLong();
        UUID key = db.queryForObject("SELECT storage_key FROM comment_attachments WHERE id=?", UUID.class, id);
        var file = paths.attachments().resolve(key.toString());
        assertArrayEquals(bytes, Files.readAllBytes(file));
        String url = "/api/tickets/" + ticketId + "/attachments/" + id + "/download";
        api.perform(get(url).header("Authorization", customer)).andExpect(status().isNotFound());
        api.perform(get(url).header("Authorization", admin)).andExpect(status().isOk()).andExpect(content().bytes(bytes));
        Files.delete(file);
        api.perform(get(url).header("Authorization", admin)).andExpect(status().isNotFound());
    }

    @Test
    void migratesExistingBinaryAttachments(@Autowired V6__externalize_ticket_attachments migration) throws Exception {
        db.execute("CREATE TEMP TABLE comment_attachments(id bigint PRIMARY KEY, content bytea NOT NULL) ON COMMIT DROP");
        db.update("INSERT INTO comment_attachments VALUES (1, ?), (2, ?)", new byte[]{1, 0, -1}, new byte[]{2, 0, -1});
        var context = org.mockito.Mockito.mock(org.flywaydb.core.api.migration.Context.class);
        org.mockito.Mockito.when(context.getConnection()).thenReturn(DataSourceUtils.getConnection(db.getDataSource()));
        migration.migrate(context);
        var keys = db.queryForList("SELECT storage_key FROM comment_attachments WHERE file_size=3 ORDER BY id", UUID.class);
        assertEquals(2, keys.size());
        for (int i = 0; i < keys.size(); i++) {
            var file = paths.attachments().resolve(keys.get(i).toString());
            try {
                assertArrayEquals(new byte[]{(byte) (i + 1), 0, -1}, Files.readAllBytes(file));
            } finally {
                Files.deleteIfExists(file);
            }
        }
        assertTrue(db.queryForList("SELECT * FROM comment_attachments").stream().noneMatch(row -> row.containsKey("content")));
    }
}
