package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.RequestReportService;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP layer of "Minhas solicitações" (SOL-04, RF042): the account of the token and the Usuário profile. */
@WebMvcTest(MyRequestsController.class)
@Import(WebSecurityTestConfig.class)
class MyRequestsControllerTest {

    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RequestReportService service;

    @Test
    void listsTheRequestsOfTheAccountOfTheToken() throws Exception {
        when(service.myRequests(ACCOUNT_ID)).thenReturn(List.of(
                new MyRequestResponse(UUID.randomUUID(), RequestType.RESERVATION, UUID.randomUUID(),
                        LocalDate.of(2026, 10, 4), LocalDate.of(2026, 10, 6), LocalTime.of(7, 0), LocalTime.of(9, 30),
                        "REJECTED", "Reprovada", "Espaço em manutenção."),
                new MyRequestResponse(UUID.randomUUID(), RequestType.SOFTWARE, UUID.randomUUID(),
                        LocalDate.of(2026, 10, 3), null, null, null, "PENDING", "Pendente", null)));

        mvc.perform(get("/my-requests").with(account("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("RESERVATION"))
                .andExpect(jsonPath("$[0].startTime").value("07:00"))
                .andExpect(jsonPath("$[0].statusLabel").value("Reprovada"))
                .andExpect(jsonPath("$[0].justification").value("Espaço em manutenção."))
                .andExpect(jsonPath("$[1].type").value("SOFTWARE"))
                .andExpect(jsonPath("$[1].statusLabel").value("Pendente"));
    }

    @Test
    void onlyTheUserProfileHasRequests() throws Exception {
        mvc.perform(get("/my-requests").with(account("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get("/my-requests")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }
}
