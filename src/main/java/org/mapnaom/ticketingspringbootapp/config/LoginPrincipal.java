package org.mapnaom.ticketingspringbootapp.config;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.springframework.security.core.userdetails.User;

public final class LoginPrincipal extends User {
    private final long id;
    private final long version;

    LoginPrincipal(UserRepository.Credentials account) {
        super(account.getUsername(), account.getPassword(), account.isActive(), true, true, true, List.of());
        this.id = account.getId();
        this.version = account.getVersion();
    }

    public long id() { return id; }
    public long version() { return version; }
}
