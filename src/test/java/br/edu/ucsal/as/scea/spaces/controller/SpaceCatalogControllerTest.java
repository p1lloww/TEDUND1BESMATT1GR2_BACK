package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.service.SpaceCatalogService;
import br.edu.ucsal.as.scea.spaces.service.dto.CatalogSoftwareResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.ReservedPeriodResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceCatalogResponse;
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

/**
 * HTTP layer of the consultation of spaces by the user (ESP-06, RF038): route, parameters, format of
 * the answer and the Usuário profile (IDA-03). The service is a mock; the rules are tested in
 * {@code SpaceCatalogServiceTest}.
 */
@WebMvcTest(SpaceCatalogController.class)
@Import(WebSecurityTestConfig.class)
class SpaceCatalogControllerTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID CENTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SpaceCatalogService service;

    @Test
    void listReturnsTheSpacesWithResourcesAndReservedPeriods() throws Exception {
        when(service.list(ACCOUNT_ID, null, null)).thenReturn(List.of(new SpaceCatalogResponse(ID, CENTER_ID,
                "LAB-01", "Laboratório 1", SpaceType.LABORATORY, null, 30, "Bloco A", true, "Desktop",
                List.of(new CatalogSoftwareResponse(UUID.randomUUID(), "VS Code", "https://code.visualstudio.com",
                        LicenseType.FREE, "Aulas de programação", List.of("Algoritmos"))),
                List.of(new ReservedPeriodResponse(LocalDate.of(2026, 10, 14), LocalTime.of(7, 0),
                        LocalTime.of(9, 30))))));

        mvc.perform(get("/spaces/catalog").with(account("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ID.toString()))
                .andExpect(jsonPath("$[0].type").value("LABORATORY"))
                .andExpect(jsonPath("$[0].capacity").value(30))
                .andExpect(jsonPath("$[0].location").value("Bloco A"))
                .andExpect(jsonPath("$[0].computerLab").value(true))
                .andExpect(jsonPath("$[0].computerTypeName").value("Desktop"))
                .andExpect(jsonPath("$[0].softwares[0].name").value("VS Code"))
                .andExpect(jsonPath("$[0].softwares[0].licenseType").value("FREE"))
                .andExpect(jsonPath("$[0].reservedPeriods[0].usageDate").value("2026-10-14"))
                .andExpect(jsonPath("$[0].reservedPeriods[0].startTime").value("07:00"))
                .andExpect(jsonPath("$[0].reservedPeriods[0].endTime").value("09:30"))
                // D39: who reserved is not shown.
                .andExpect(jsonPath("$[0].reservedPeriods[0].requesterName").doesNotExist())
                .andExpect(jsonPath("$[0].reservedPeriods[0].reservationId").doesNotExist());
    }

    @Test
    void listPassesTheRangeOfDates() throws Exception {
        LocalDate day = LocalDate.of(2026, 10, 14);
        when(service.list(ACCOUNT_ID, day, day)).thenReturn(List.of());

        mvc.perform(get("/spaces/catalog").with(account("USER")).param("from", "2026-10-14").param("to", "2026-10-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void invalidDateReturns400() throws Exception {
        mvc.perform(get("/spaces/catalog").with(account("USER")).param("from", "amanhã"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void accountWithoutProfessorReturns422() throws Exception {
        when(service.list(ACCOUNT_ID, null, null)).thenThrow(new BusinessRuleException(
                "Sua conta não tem docente ativo vinculado e não pode registrar solicitações."));

        mvc.perform(get("/spaces/catalog").with(account("USER")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message")
                        .value("Sua conta não tem docente ativo vinculado e não pode registrar solicitações."));
    }

    @Test
    void withoutTokenReturns401AndWithoutTheUserProfileReturns403() throws Exception {
        mvc.perform(get("/spaces/catalog"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/spaces/catalog").with(account("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/spaces/catalog").with(account("COLLABORATOR")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    /** A valid token of the account, with the given profiles, as the JWT converter of IDA-02 builds it. */
    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }
}
