package org.mapnaom.ticketingspringbootapp.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.service.*;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ControllerContractTests {
    private final CategoryService categories = mock(CategoryService.class);
    private final MockMvc api = MockMvcBuilders.standaloneSetup(
                    new AuthController(mock(AuthService.class)), new DashboardController(mock(DashboardService.class)),
                    new TicketController(mock(TicketService.class)), new CategoryController(categories),
                    new UserController(mock(UserService.class)), new CustomerController(mock(CustomerService.class)),
                    new ContractController(mock(ContractService.class)), new PermissionController(mock(PermissionService.class)))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void exposesEveryDocumentedMethodAndPath() throws Exception {
        Set<String> expected = new TreeSet<>();
        Pattern.compile("<summary>([A-Z]+ /api/[^<]+)</summary>")
                .matcher(Files.readString(Path.of("docs/API_CONTRACT.md")))
                .results().forEach(match -> expected.add(match.group(1)));

        Set<String> actual = new TreeSet<>();
        var mappings = api.getDispatcherServlet().getWebApplicationContext().getBean(RequestMappingHandlerMapping.class);
        mappings.getHandlerMethods().keySet().forEach(mapping ->
                mapping.getMethodsCondition().getMethods().forEach(method ->
                        mapping.getPatternValues().forEach(path -> actual.add(method + " " + path))));
        assertEquals(expected, actual);
    }

    @Test
    void deleteReturnsAnEmpty204() throws Exception {
        api.perform(delete("/api/categories/4"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(categories).delete(null, 4L);
    }

    @Test
    void rejectsBlankCategoryBeforeCallingService() throws Exception {
        api.perform(post("/api/categories").contentType("application/json")
                        .content("{\"name\":\" \",\"description\":null,\"active\":true}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.path").value("/categories"))
                .andExpect(jsonPath("$.fieldErrors.name").isString());
        verifyNoInteractions(categories);
    }
}
