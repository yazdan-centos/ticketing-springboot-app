package org.mapnaom.ticketingspringbootapp.controller;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.mapper.UserMapper;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.service.impl.UserServiceImpl;
import org.mapstruct.factory.Mappers;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserControllerTests {
    private final UserRepository users = mock(UserRepository.class);
    private final User row = new User();
    private MockMvc api;

    @BeforeEach
    void setup() {
        row.setId(5L);
        row.setPassword("existing hash");
        when(users.lockById(5L)).thenReturn(Optional.of(row));
        when(users.saveAndFlush(row)).thenReturn(row);
        var service = new UserServiceImpl(users, mock(), mock(), Mappers.getMapper(UserMapper.class),
                mock(CustomerRepository.class), mock(PasswordEncoder.class));
        api = MockMvcBuilders.standaloneSetup(new UserController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void trimsBeforeValidationAndPreservesOmittedPassword() throws Exception {
        when(users.idByUsername("alex")).thenReturn(Optional.of(5L));
        when(users.idByEmail("alex@example.org")).thenReturn(Optional.of(5L));
        api.perform(put("/api/users/5").contentType("application/json").content("""
                {"username":" alex ","fullName":" Alex ","email":" alex@example.org ",
                 "phone":null,"role":"EXPERT","customerId":null,"active":true,"version":0}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alex"))
                .andExpect(jsonPath("$.email").value("alex@example.org"))
                .andExpect(jsonPath("$.fullName").value("Alex"));
        assertEquals("existing hash", row.getPassword());
    }

    @Test
    void requiresTheVersionFromTheEditedUser() throws Exception {
        row.setVersion(7L);
        String body = """
                {"username":"expert2","fullName":"Edited","email":"expert2@example.org",
                 "phone":null,"role":"EXPERT","customerId":null,"active":true%s}
                """;
        api.perform(put("/api/users/5").contentType("application/json").content(body.formatted("")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.version").exists());
        api.perform(put("/api/users/5").contentType("application/json").content(body.formatted(",\"version\":6")))
                .andExpect(status().isConflict());
        api.perform(put("/api/users/5").contentType("application/json").content(body.formatted(",\"version\":7")))
                .andExpect(status().isOk());
        verify(users).saveAndFlush(row);
    }

    @Test
    void identifiesInvalidPhoneAndMissingOrUnknownCustomer() throws Exception {
        String body = """
                {"username":"alex","fullName":"Alex","email":"alex@example.org",
                 "phone":"%s","role":"CUSTOMER","customerId":%s,"active":true,"version":0}
                """;
        api.perform(put("/api/users/5").contentType("application/json").content(body.formatted("123", 8)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.phone").exists());
        for (String id : new String[]{"null", "8"}) {
            api.perform(put("/api/users/5").contentType("application/json").content(body.formatted("", id)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.customerId").exists());
        }
        verify(users, never()).saveAndFlush(any());
    }
}
