package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import java.util.List;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public interface UserRepository extends JpaRepository<User, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(long id);

    List<User> findByRoleOrderByFullNameAscIdAsc(Role role);

    List<User> findByActiveTrueAndRoleIn(List<Role> roles);

    interface Credentials {
        long getId();
        long getVersion();
        String getUsername();
        String getPassword();
        boolean isActive();
    }

    Optional<Credentials> findByUsernameIgnoreCase(String username);
    @Query("select u.id from User u where lower(u.username) = lower(:username)")
    Optional<Long> idByUsername(String username);

    @Query("select u.id from User u where u.email = :email")
    Optional<Long> idByEmail(String email);

    boolean existsByCustomerId(long id);

    @Query("select u.id from User u where u.role = :role and u.customer.id = :customerId and u.active = true order by u.id")
    List<Long> findActiveIdsByRoleAndCustomerId(Role role, long customerId);
}
