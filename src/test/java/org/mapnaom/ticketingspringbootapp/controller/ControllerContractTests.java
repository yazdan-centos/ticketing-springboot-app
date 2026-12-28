package org.mapnaom.ticketingspringbootapp.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;
import org.mapnaom.ticketingspringbootapp.service.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ControllerContractTests {
    private final ContractService contracts = mock(ContractService.class);
    private final CategoryService categories = mock(CategoryService.class);
    private final TicketService tickets = mock(TicketService.class);
    private final MockMvc api = MockMvcBuilders.standaloneSetup(
                    new OptionsController(), new AuthController(mock(AuthService.class)), new DashboardController(mock(DashboardService.class)),
                    new TicketController(tickets), new CategoryController(categories),
                    new UserController(mock(UserService.class)), new CustomerController(mock(CustomerService.class)),
                    new ContractController(contracts), new PermissionController(mock(PermissionService.class)))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void downloadsContractScanAsAttachment(@org.junit.jupiter.api.io.TempDir Path directory) throws Exception {
        byte[] bytes = "%PDF-1.7\n%%EOF".getBytes();
        Path file = Files.write(directory.resolve("contract_8.pdf"), bytes);
        when(contracts.downloadScan(8L)).thenReturn(new org.springframework.core.io.FileSystemResource(file));
        api.perform(get("/api/contracts/8/scan/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")))
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void exposesPersianOptionLabelsAndEnumValues() throws Exception {
        api.perform(get("/api/options/priorities")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].value").value("LOW"))
                .andExpect(jsonPath("$[0].lable").value("کم"));
        api.perform(get("/api/options/statuses")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].value").value("OPEN"))
                .andExpect(jsonPath("$[0].lable").value("باز"));
        api.perform(get("/api/options/contract-statuses")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].value").value("ACTIVE"))
                .andExpect(jsonPath("$[0].lable").value("فعال"));
    }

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

    private static final String TICKET = """
            {"title":"t","description":"d","priority":"LOW","categoryId":4,"customerId":1,"contractId":null,"assigneeId":null}""";

    @Test
    void resolvesAndClosesThroughDedicatedActions() throws Exception {
        api.perform(post("/api/tickets/4/resolve")).andExpect(status().isOk());
        verify(tickets).resolve(isNull(), eq(4L));
        api.perform(post("/api/tickets/4/close")).andExpect(status().isOk());
        verify(tickets).close(isNull(), eq(4L));
    }

    @Test
    void createsTicketFromJson() throws Exception {
        api.perform(post("/api/tickets").contentType("application/json").content(TICKET))
                .andExpect(status().isCreated());
        verify(tickets).create(isNull(), any(TicketRequest.class));
        verifyNoMoreInteractions(tickets);
    }

    @Test
    void createsTicketFromMultipartWithFiles() throws Exception {
        var first = new MockMultipartFile("files", "a.pdf", "application/pdf", new byte[]{1});
        var second = new MockMultipartFile("files", "b.png", "image/png", new byte[]{2});
        api.perform(multipart("/api/tickets")
                        .file(new MockMultipartFile("ticket", "blob", "application/json", TICKET.getBytes()))
                        .file(first).file(second))
                .andExpect(status().isCreated());
        verify(tickets).create(isNull(), argThat(request -> request.title().equals("t") && request.categoryId() == 4),
                eq(List.of(first, second)));
    }

    @Test
    void rejectsInvalidMultipartTicketBeforeCallingService() throws Exception {
        api.perform(multipart("/api/tickets")
                        .file(new MockMultipartFile("ticket", "blob", "application/json",
                                TICKET.replace("\"t\"", "\" \"").getBytes()))
                        .file(new MockMultipartFile("files", "a.pdf", "application/pdf", new byte[]{1})))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tickets);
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
