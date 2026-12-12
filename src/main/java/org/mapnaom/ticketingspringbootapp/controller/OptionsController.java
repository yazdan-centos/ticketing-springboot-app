package org.mapnaom.ticketingspringbootapp.controller;

import org.mapnaom.ticketingspringbootapp.enums.Role;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/options")
@PreAuthorize("isAuthenticated()")
public class OptionsController {
    public record Option(String lable, String value) {}

    @GetMapping("/roles")
    public List<Option> roles() {
        return options(Role.values(), role -> switch (role) {
            case ADMIN -> "مدیر سیستم";
            case MANAGER -> "مدیر";
            case EXPERT -> "کارشناس";
            case CUSTOMER -> "مشتری";
        });
    }

    @GetMapping("/user-statuses")
    public List<Option> userStatuses() {
        return List.of(new Option("فعال", "true"), new Option("غیرفعال", "false"));
    }

    @GetMapping("/statuses")
    public List<Option> statuses() {
        return options(TicketStatus.values(), TicketStatus::label);
    }

    @GetMapping("/priorities")
    public List<Option> priorities() {
        return options(TicketPriority.values(), TicketPriority::label);
    }

    @GetMapping("/contract-statuses")
    public List<Option> contractStatuses() {
        return options(ContractStatus.values(), ContractStatus::label);
    }

    private static <E extends Enum<E>> List<Option> options(E[] values, Function<E, String> label) {
        return Arrays.stream(values).map(value -> new Option(label.apply(value), value.name())).toList();
    }
}
