package org.mapnaom.ticketingspringbootapp.config;

import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("dev & !prod")
@ConfigurationProperties("ticketing.seed")
@Setter
class SeedProperties {
    boolean rolePermissions = true;
    boolean categories = true;
    boolean customers = true;
    boolean contracts = true;
    boolean users = true;
    boolean tickets = true;
}
