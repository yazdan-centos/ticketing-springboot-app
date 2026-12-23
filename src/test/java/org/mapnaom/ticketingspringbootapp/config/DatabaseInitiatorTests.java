package org.mapnaom.ticketingspringbootapp.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapnaom.ticketingspringbootapp.entity.RolePermission;
import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.repository.*;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Spy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.ArrayList;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DatabaseInitiatorTests {
    @Mock CategoryRepository categories;
    @Mock CustomerRepository customers;
    @Mock ContractRepository contracts;
    @Mock UserRepository users;
    @Mock TicketRepository tickets;
    @Mock RolePermissionRepository permissions;
    @Mock PasswordEncoder passwords;
    @Mock JdbcTemplate jdbc;
    @Spy SeedProperties seed = new SeedProperties();
    @InjectMocks DatabaseInitiator initiator;

    @Test
    void registersOnlyInDevAndRespectsSeedOptOut() {
        assertThat(registersInitiator(null, "dev")).isTrue();
        assertThat(registersInitiator(false, "dev")).isFalse();
        assertThat(registersInitiator(null)).isFalse();
        assertThat(registersInitiator(true, "test")).isFalse();
        assertThat(registersInitiator(true, "prod")).isFalse();
        assertThat(registersInitiator(true, "dev", "prod")).isFalse();
    }

    private boolean registersInitiator(Boolean enabled, String... profiles) {
        try (var context = new AnnotationConfigApplicationContext()) {
            var environment = context.getEnvironment();
            environment.getPropertySources().remove("systemEnvironment");
            environment.getPropertySources().remove("systemProperties");
            environment.setActiveProfiles(profiles);
            if (enabled != null) {
                TestPropertyValues.of("ticketing.seed.enabled=" + enabled).applyTo(environment);
            }
            context.register(DatabaseInitiator.class);
            return context.containsBeanDefinition("databaseInitiator");
        }
    }

    @Test
    void emptyDatabaseSeedsTicketsWithLinkedEntitiesAndEncodedPasswords() {
        // given
        returnSavedEntities();
        when(passwords.encode(anyString())).thenReturn("encoded");

        // when
        initiator.run();

        // then
        verify(categories, times(6)).save(any());
        verify(customers, times(5)).save(any());
        verify(contracts, times(6)).save(any());
        verify(users, times(7)).save(any());
        var saved = ArgumentCaptor.forClass(Ticket.class);
        verify(tickets, times(14)).save(saved.capture());
        assertThat(saved.getAllValues()).filteredOn(t -> t.getCode().equals("TKT-1004"))
                .singleElement().satisfies(t -> {
                    assertThat(t.getAssignee().getUsername()).isEqualTo("expert2");
                    assertThat(t.getCreatedBy().getUsername()).isEqualTo("customer3");
                    assertThat(t.getCreatedBy().getPassword()).isEqualTo("encoded");
                    assertThat(t.getCategory().getName()).isEqualTo("پشتیبانی فنی");
                    assertThat(t.getContract().getCode()).isEqualTo("CT-1405-003");
                    assertThat(t.getContract().getCustomer()).isSameAs(t.getCustomer());
                    assertThat(t.getUpdatedAt()).isEqualTo("2026-12-06T09:40:00Z");
                });
    }

    @Test
    void backfillsMissingPermissionsEvenWhenApplicationDataExists() {
        // given
        existingDomainData();

        // when
        initiator.run();

        // then
        var saved = ArgumentCaptor.forClass(RolePermission.class);
        verify(permissions, times(61)).save(saved.capture());
        assertThat(saved.getAllValues())
                .extracting(RolePermission::getRole, RolePermission::getPermissionKey)
                .doesNotHaveDuplicates();
        assertThat(saved.getAllValues()).filteredOn(p -> p.getRole() == Role.CUSTOMER)
                .extracting(RolePermission::getPermissionKey)
                .containsExactlyInAnyOrder("dashboard.view", "tickets.view", "tickets.create", "tickets.comment");
        verifyNoDomainWrites();
    }

    @Test
    void restartPreservesExistingPermissionsAndDomainData() {
        // given
        when(permissions.count()).thenReturn(1L);
        existingDomainData();

        // when
        initiator.run();

        // then
        verify(permissions, never()).save(any());
        verifyNoDomainWrites();
    }

    @Test
    void lockFailureStopsSeedingBeforeRepositoryAccess() {
        // given
        var failure = new CannotAcquireLockException("lock unavailable");
        doThrow(failure).when(jdbc).execute(startsWith("LOCK TABLE"));

        // when
        var thrown = catchThrowable(() -> initiator.run());

        // then
        assertThat(thrown).isSameAs(failure);
        verifyNoInteractions(categories, customers, contracts, users, tickets, permissions, passwords);
    }

    @Test
    void disabledGroupsAreSkippedAndCanBeEnabledLater() {
        returnSavedEntities();
        seed.rolePermissions = seed.categories = seed.contracts = seed.users = seed.tickets = false;
        initiator.run();
        verify(customers, times(5)).save(any());
        verifyNoInteractions(permissions, categories, users, contracts, tickets, passwords);

        when(customers.count()).thenReturn(5L);
        seed.categories = seed.contracts = seed.users = seed.tickets = true;
        initiator.run();
        verify(customers, times(5)).save(any());
        verify(tickets, times(14)).save(any());
    }

    @Test
    void missingCustomersSkipDependentGroups() {
        seed.customers = false;
        initiator.run();
        verify(categories, times(6)).save(any());
        verify(customers, never()).save(any());
        verify(contracts, never()).save(any());
        verify(users, never()).save(any());
        verify(tickets, never()).save(any());
        verifyNoInteractions(passwords);
    }

    private void existingDomainData() {
        when(categories.count()).thenReturn(1L);
        when(customers.count()).thenReturn(1L);
        when(contracts.count()).thenReturn(1L);
        when(users.count()).thenReturn(1L);
        when(tickets.count()).thenReturn(1L);
    }

    private void returnSavedEntities() {
        rememberRows(categories);
        rememberRows(customers);
        rememberRows(contracts);
        rememberRows(users);
    }

    private <T> void rememberRows(JpaRepository<T, Long> repository) {
        var rows = new ArrayList<T>();
        when(repository.findAll()).thenReturn(rows);
        when(repository.save(any())).thenAnswer(call -> {
            T row = call.getArgument(0);
            rows.add(row);
            return row;
        });
    }

    private void verifyNoDomainWrites() {
        verify(jdbc, never()).execute(startsWith("ALTER TABLE"));
        verify(categories, never()).save(any());
        verify(customers, never()).save(any());
        verify(contracts, never()).save(any());
        verify(users, never()).save(any());
        verify(tickets, never()).save(any());
        verifyNoInteractions(passwords);
    }
}
