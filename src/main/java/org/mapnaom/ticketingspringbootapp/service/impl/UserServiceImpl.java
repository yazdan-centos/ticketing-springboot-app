package org.mapnaom.ticketingspringbootapp.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.*;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.domain.*;
import org.mapnaom.ticketingspringbootapp.dto.*;
import org.mapnaom.ticketingspringbootapp.mapping.ApiMapper;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.service.UserService;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository users;
    private final ApiMapper mapper;
    private final PasswordEncoder passwords;

    private User find(Long id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Override @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(UserFilter filter, Pageable page) {
        Page<User> result = users.findAll((root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.role() != null) conditions.add(cb.equal(root.get("role"), filter.role()));
            if (filter.active() != null) conditions.add(cb.equal(root.get("active"), filter.active()));
            if (filter.search() != null) {
                String pattern = "%" + filter.search().toLowerCase(Locale.ROOT) + "%";
                conditions.add(cb.or(cb.like(cb.lower(root.get("username")), pattern),
                        cb.like(cb.lower(root.get("fullName")), pattern), cb.like(cb.lower(root.get("email")), pattern)));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        }, Queries.sort(page, Set.of("id","username","fullName","email","active","role","createdAt")));
        return PageResponse.from(result.map(mapper::user));
    }

    @Override @Transactional(readOnly = true)
    public UserResponse get(Long id) { return mapper.user(find(id)); }

    @Override
    public UserResponse create(UserRequest request) { return save(new User(), request); }

    @Override
    public UserResponse update(Long id, UserRequest request) { return save(find(id), request); }

    private UserResponse save(User user, UserRequest request) {
        if ((request.role() == Role.CUSTOMER) != (request.customerId() != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customer accounts require a customer ID reserved for that role");
        }
        String password = request.password();
        if (password != null && !password.isBlank()) {
            if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password requires at least 8 characters and at most 72 UTF-8 bytes");
            }
            user.setPasswordHash(passwords.encode(password));
        } else if (user.getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password required");
        }
        mapper.apply(request, user);
        return mapper.user(users.saveAndFlush(user));
    }

    @Override
    public void delete(Long id) { users.delete(find(id)); }
}
