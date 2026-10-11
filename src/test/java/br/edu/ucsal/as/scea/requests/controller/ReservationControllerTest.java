package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.service.ReservationService;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the reservation request (SOL-02, RF039): route, status codes, validation, error
 * format, the requester taken from the token (D06) and the Usuário profile (IDA-03). The service is
 * a mock; the rules are tested in {@code ReservationServiceTest} and {@code ReservationTest}.
 */
@WebMvcTest(ReservationController.class)
@Import(WebSecurityTestConfig.class)
class ReservationControllerTest {

    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");
    private static final UUID SPACE_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID RESERVATION_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID PROFESSOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID CENTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static final String BODY = """
            {"spaceId": "%s", "usageDate": "2026-10-13", "startTime": "07:00", "endTime": "09:30"}"""
            .formatted(SPACE_ID);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ReservationService service;

    @Test
    void createReturns201WithTheRequesterFilledByTheBack() throws Exception {
        when(service.create(eq(ACCOUNT_ID), any(CreateReservationRequest.class))).thenReturn(response());

        mvc.perform(post("/reservations").with(account("USER")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(RESERVATION_ID.toString()))
                .andExpect(jsonPath("$.requesterName").value("Ana Souza"))
                .andExpect(jsonPath("$.requesterCenterName").value("CCET"))
                .andExpect(jsonPath("$.requestDate").value("2026-10-11"))
                .andExpect(jsonPath("$.usageDate").value("2026-10-13"))
                .andExpect(jsonPath("$.startTime").value("07:00"))
                .andExpect(jsonPath("$.endTime").value("09:30"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.statusLabel").value("Pendente"));

        ArgumentCaptor<CreateReservationRequest> sent = ArgumentCaptor.forClass(CreateReservationRequest.class);
        verify(service).create(eq(ACCOUNT_ID), sent.capture());
        assertThat(sent.getValue()).isEqualTo(new CreateReservationRequest(SPACE_ID, LocalDate.of(2026, 10, 13),
                LocalTime.of(7, 0), LocalTime.of(9, 30)));
    }

    @Test
    void requesterSentInTheBodyIsRefused() throws Exception {
        // D06: the requester, the CA and the date come from the account; the body cannot choose them.
        mvc.perform(post("/reservations").with(account("USER")).contentType(MediaType.APPLICATION_JSON).content("""
                        {"spaceId": "%s", "usageDate": "2026-10-13", "startTime": "07:00", "endTime": "09:30",
                         "requesterProfessorId": "%s"}""".formatted(SPACE_ID, PROFESSOR_ID)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void createValidatesTheBody() throws Exception {
        mvc.perform(post("/reservations").with(account("USER")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("spaceId")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("usageDate")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("startTime")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("endTime")));
        verifyNoInteractions(service);
    }

    @Test
    void businessRuleReturns422WithTheMessageInPortuguese() throws Exception {
        when(service.create(eq(ACCOUNT_ID), any(CreateReservationRequest.class))).thenThrow(new BusinessRuleException(
                "spaceId", "Só é possível solicitar espaços da IES do centro acadêmico ao qual o seu docente está vinculado."));

        mvc.perform(post("/reservations").with(account("USER")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(
                        "Só é possível solicitar espaços da IES do centro acadêmico ao qual o seu docente está vinculado."));
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mvc.perform(post("/reservations").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Não autenticado"));
        verifyNoInteractions(service);
    }

    @Test
    void accountWithoutTheUserProfileReturns403() throws Exception {
        // IDA-03: the initial administrator has only ADMIN and does not request spaces (D15, RN030).
        mvc.perform(post("/reservations").with(account("ADMIN")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Acesso negado"));
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- helpers

    /** A valid token of the account, with the given profiles, as the JWT converter of IDA-02 builds it. */
    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }

    private static ReservationResponse response() {
        return new ReservationResponse(RESERVATION_ID, SPACE_ID, PROFESSOR_ID, "Ana Souza", CENTER_ID, "CCET",
                LocalDate.of(2026, 10, 11), LocalDate.of(2026, 10, 13), LocalTime.of(7, 0), LocalTime.of(9, 30),
                ReservationStatus.PENDING, "Pendente");
    }
}
