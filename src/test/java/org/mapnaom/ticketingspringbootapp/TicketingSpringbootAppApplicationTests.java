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

@SpringBootTest(properties = "ticketing.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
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
        api = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String login(String role, Long customerId) throws Exception {
        String name = UUID.randomUUID().toString();
        String password = UUID.randomUUID().toString();
        db.update("""
                INSERT INTO app_users(username, password_hash, full_name, email, role, active,
                                      customer_id, created_at, updated_at, created_by)
                VALUES (?, ?, 'Test User', 'test@example.test', ?, true, ?, now(), now(), 'test')
                """, name, passwords.encode(password), role, customerId);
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
                                {"title":"Printer","description":"Offline","priority":"LOW","customerId":2,"categoryId":1}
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
                        .content(json.writeValueAsString(java.util.Map.of("username", username, "password", username,
                                "fullName", "Support", "email", "support@example.test", "role", "EXPERT", "active", true))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long expertId = json.readTree(user).get("id").asLong();
        String ticket = api.perform(post("/api/tickets").header("Authorization", admin).contentType("application/json")
                        .content("""
                                {"title":"Printer","description":"Offline","priority":"HIGH","customerId":1,"categoryId":1}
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
                .andExpect(jsonPath("$.path").value("/api/users"));
        String token = login("CUSTOMER", 11L);
        api.perform(post("/api/tickets").header("Authorization", token).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString());
        db.update("UPDATE app_users SET active = false WHERE customer_id = 11");
        entities.clear();
        api.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }
}
