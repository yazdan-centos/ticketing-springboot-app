package org.mapnaom.ticketingspringbootapp;

import java.util.UUID;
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

@SpringBootTest(properties = {"ticketing.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "ticketing.seed.enabled=false"})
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
                {"name":" Support ","description":null,"active":true}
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
        for (String status : new String[]{"OPEN", "IN_PROGRESS", "WAITING_CUSTOMER", "RESOLVED", "CLOSED"}) {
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
                .andExpect(jsonPath("$[0].tickets[0].status").value("WAITING_CUSTOMER"))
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
                                "support@example.test", null, org.mapnaom.ticketingspringbootapp.enums.Role.EXPERT, true, null, username))))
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
        api.perform(post("/api/tickets/{id}/status", id).header("Authorization", admin).contentType("application/json")
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assigneeName").value("Support"));
    }

    @Test
    void errorsHaveConsistentShapeAndInactiveAccountsLoseAccess() throws Exception {
        api.perform(get("/api/users")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.path").value("/users"));
        String token = login("CUSTOMER", 11L);
        api.perform(post("/api/tickets").header("Authorization", token).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString());
        db.update("UPDATE users SET active = false WHERE customer_id = 11");
        entities.clear();
        api.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }
}
