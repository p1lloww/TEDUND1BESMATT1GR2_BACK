package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.RequestReportPdf;
import br.edu.ucsal.as.scea.requests.service.RequestReportService;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RequestReportController.class)
@Import(WebSecurityTestConfig.class)
class RequestReportControllerTest {

    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000012");
    private static final UUID PROFESSOR_ID = UUID.randomUUID();
    private static final UUID CENTER_ID = UUID.randomUUID();
    private static final LocalDate FROM = LocalDate.of(2026, 10, 1);
    private static final LocalDate TO = LocalDate.of(2026, 10, 31);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RequestReportService service;

    @MockitoBean
    private RequestReportPdf pdf;

    @Test
    void collaboratorGetsTheJsonReportOfThePeriod() throws Exception {
        when(service.collaboratorReport(ACCOUNT_ID, FROM, TO))
                .thenReturn(report(RequestReportResponse.Audience.COLLABORATOR));

        mvc.perform(get("/request-reports/collaborator")
                        .param("from", FROM.toString()).param("to", TO.toString())
                        .with(account("COLLABORATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audience").value("COLLABORATOR"))
                .andExpect(jsonPath("$.from").value("2026-10-01"))
                .andExpect(jsonPath("$.to").value("2026-10-31"))
                .andExpect(jsonPath("$.professorName").value("Ana Souza"));
    }

    @Test
    void userExportsTheSameReportAsPdf() throws Exception {
        RequestReportResponse report = report(RequestReportResponse.Audience.USER);
        byte[] bytes = "%PDF-test".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        when(service.userReport(ACCOUNT_ID, FROM, TO)).thenReturn(report);
        when(pdf.render(report)).thenReturn(bytes);

        mvc.perform(get("/request-reports/user.pdf")
                        .param("from", FROM.toString()).param("to", TO.toString())
                        .with(account("USER")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"relatorio-usuario-2026-10-01-a-2026-10-31.pdf\""))
                .andExpect(content().bytes(bytes));
        verify(pdf).render(report);
    }

    @Test
    void eachReportRequiresItsProfileAndAuthentication() throws Exception {
        mvc.perform(get("/request-reports/collaborator").param("from", FROM.toString())
                        .param("to", TO.toString()).with(account("USER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/request-reports/user").param("from", FROM.toString())
                        .param("to", TO.toString()).with(account("COLLABORATOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/request-reports/user").param("from", FROM.toString()).param("to", TO.toString()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service, pdf);
    }

    private static RequestReportResponse report(RequestReportResponse.Audience audience) {
        return new RequestReportResponse(audience, FROM, TO, PROFESSOR_ID, "Ana Souza", CENTER_ID, "CCET",
                List.of(), List.of());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor account(String role) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
