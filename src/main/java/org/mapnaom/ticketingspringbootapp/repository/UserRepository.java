package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import java.util.List;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public interface UserRepository extends JpaRepository<User, Long> {
    List<User> findByRoleOrderByFullNameAscIdAsc(Role role);

    java.util.Optional<User> findByUsernameIgnoreCase(String username);
    @Query("select u.id from User u where lower(u.username) = lower(:username)")
    Optional<Long> idByUsername(String username);

    @Query("select u.id from User u where u.email = :email")
    Optional<Long> idByEmail(String email);

    boolean existsByCustomerId(long id);
}
