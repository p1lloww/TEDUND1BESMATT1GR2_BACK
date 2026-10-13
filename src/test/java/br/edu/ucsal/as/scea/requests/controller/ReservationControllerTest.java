package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.service.ReservationService;
import br.edu.ucsal.as.scea.requests.service.dto.AvailabilityResponse;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.requests.service.dto.UpdateReservationRequest;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the reservation request (SOL-02, SOL-03, RF039 to RF041): route, status codes, validation, error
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

    // ---------------------------------------------------------------- availability (SOL-08, RF038)

    @Test
    void userChecksAvailabilityWithIsoDateAndTimes() throws Exception {
        when(service.availability(ACCOUNT_ID, SPACE_ID, LocalDate.of(2026, 10, 13),
                LocalTime.of(9, 0), LocalTime.of(10, 0)))
                .thenReturn(new AvailabilityResponse(SPACE_ID, LocalDate.of(2026, 10, 13),
                        LocalTime.of(9, 0), LocalTime.of(10, 0), false));

        mvc.perform(get("/reservations/availability").with(account("USER"))
                        .param("spaceId", SPACE_ID.toString())
                        .param("date", "2026-10-13")
                        .param("startTime", "09:00")
                        .param("endTime", "10:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spaceId").value(SPACE_ID.toString()))
                .andExpect(jsonPath("$.date").value("2026-10-13"))
                .andExpect(jsonPath("$.startTime").value("09:00"))
                .andExpect(jsonPath("$.endTime").value("10:00"))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void availabilityRequiresEveryParameterAndTheUserProfile() throws Exception {
        mvc.perform(get("/reservations/availability").with(account("USER"))
                        .param("spaceId", SPACE_ID.toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/reservations/availability").with(account("ADMIN"))
                        .param("spaceId", SPACE_ID.toString())
                        .param("date", "2026-10-13")
                        .param("startTime", "09:00")
                        .param("endTime", "10:00"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/reservations/availability"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- update and cancel (SOL-03)

    @Test
    void updateReturns200AndSendsTheAccountOfTheToken() throws Exception {
        when(service.update(eq(ACCOUNT_ID), eq(RESERVATION_ID), any(UpdateReservationRequest.class)))
                .thenReturn(response());

        mvc.perform(put("/reservations/{id}", RESERVATION_ID).with(account("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(RESERVATION_ID.toString()));

        verify(service).update(ACCOUNT_ID, RESERVATION_ID, new UpdateReservationRequest(SPACE_ID,
                LocalDate.of(2026, 10, 13), LocalTime.of(7, 0), LocalTime.of(9, 30)));
    }

    @Test
    void updateValidatesTheBodyAndRefusesUnknownFields() throws Exception {
        mvc.perform(put("/reservations/{id}", RESERVATION_ID).with(account("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("spaceId")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("endTime")));
        // The status changes only through its own routes (D11), never in the edit.
        mvc.perform(put("/reservations/{id}", RESERVATION_ID).with(account("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"spaceId": "%s", "usageDate": "2026-10-13", "startTime": "07:00", "endTime": "09:30",
                         "status": "APPROVED"}""".formatted(SPACE_ID)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void cancelReturns200WithTheCanceledRequest() throws Exception {
        ReservationResponse pending = response();
        when(service.cancel(ACCOUNT_ID, RESERVATION_ID)).thenReturn(new ReservationResponse(pending.id(),
                pending.spaceId(), pending.requesterProfessorId(), pending.requesterName(), pending.requesterCenterId(),
                pending.requesterCenterName(), pending.requestDate(), pending.usageDate(), pending.startTime(),
                pending.endTime(), ReservationStatus.CANCELED, "Cancelada"));

        mvc.perform(patch("/reservations/{id}/cancel", RESERVATION_ID).with(account("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.statusLabel").value("Cancelada"));
    }

    @Test
    void someoneElsesRequestReturns422AndAnUnknownOne404() throws Exception {
        when(service.cancel(ACCOUNT_ID, RESERVATION_ID))
                .thenThrow(new BusinessRuleException("Só o autor pode editar ou cancelar a solicitação de reserva."));
        UUID unknown = UUID.randomUUID();
        when(service.cancel(ACCOUNT_ID, unknown))
                .thenThrow(new ResourceNotFoundException("Solicitação de reserva não encontrada."));

        mvc.perform(patch("/reservations/{id}/cancel", RESERVATION_ID).with(account("USER")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Só o autor pode editar ou cancelar a solicitação de reserva."));
        mvc.perform(patch("/reservations/{id}/cancel", unknown).with(account("USER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateAndCancelNeedTheUserProfileAndThereIsNoDelete() throws Exception {
        mvc.perform(put("/reservations/{id}", RESERVATION_ID).with(account("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/cancel", RESERVATION_ID).with(account("COLLABORATOR")))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/cancel", RESERVATION_ID)).andExpect(status().isUnauthorized());
        // D07: cancelling keeps the request; there is no DELETE.
        mvc.perform(delete("/reservations/{id}", RESERVATION_ID).with(account("USER")))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- pending list (SOL-04, RF030)

    @Test
    void collaboratorGetsThePendingPageOfTheirCenter() throws Exception {
        when(service.listPending(ACCOUNT_ID, 1, 10)).thenReturn(new PageResponse<>(List.of(response()), 1, 10, 11, 2));

        mvc.perform(get("/reservations/pending").with(account("USER", "COLLABORATOR"))
                        .param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].requesterName").value("Ana Souza"))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.totalElements").value(11));
    }

    @Test
    void thePendingListIsOnlyForTheCollaborator() throws Exception {
        // RN015: the profile Usuário requests; only the Colaborador reviews.
        mvc.perform(get("/reservations/pending").with(account("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/reservations/pending").with(account("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get("/reservations/pending")).andExpect(status().isUnauthorized());
        mvc.perform(get("/reservations/pending").with(account("COLLABORATOR")).param("size", "101"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- approval (SOL-05, RF031)

    @Test
    void collaboratorApprovesAndGetsTheApprovedRequest() throws Exception {
        ReservationResponse pending = response();
        when(service.approve(ACCOUNT_ID, RESERVATION_ID)).thenReturn(new ReservationResponse(pending.id(),
                pending.spaceId(), pending.requesterProfessorId(), pending.requesterName(), pending.requesterCenterId(),
                pending.requesterCenterName(), pending.requestDate(), pending.usageDate(), pending.startTime(),
                pending.endTime(), ReservationStatus.APPROVED, "Aprovada"));

        mvc.perform(patch("/reservations/{id}/approve", RESERVATION_ID).with(account("USER", "COLLABORATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.statusLabel").value("Aprovada"));
    }

    @Test
    void overlappingApprovalReturns409WithTheConflictingPeriod() throws Exception {
        when(service.approve(ACCOUNT_ID, RESERVATION_ID)).thenThrow(new ConflictException(
                "O espaço já tem reserva aprovada que se sobrepõe a este horário: 09:00 às 10:00."));

        mvc.perform(patch("/reservations/{id}/approve", RESERVATION_ID).with(account("COLLABORATOR")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("O espaço já tem reserva aprovada que se sobrepõe a este horário: 09:00 às 10:00."));
    }

    @Test
    void onlyTheCollaboratorApproves() throws Exception {
        mvc.perform(patch("/reservations/{id}/approve", RESERVATION_ID).with(account("USER")))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/approve", RESERVATION_ID).with(account("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/approve", RESERVATION_ID)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- reject (SOL-06, RF032, RN021)

    @Test
    void collaboratorRejectsWithJustification() throws Exception {
        ReservationResponse pending = response();
        when(service.reject(ACCOUNT_ID, RESERVATION_ID, "Espaço em manutenção.")).thenReturn(new ReservationResponse(
                pending.id(), pending.spaceId(), pending.requesterProfessorId(), pending.requesterName(),
                pending.requesterCenterId(), pending.requesterCenterName(), pending.requestDate(), pending.usageDate(),
                pending.startTime(), pending.endTime(), ReservationStatus.REJECTED, "Reprovada"));

        mvc.perform(patch("/reservations/{id}/reject", RESERVATION_ID).with(account("USER", "COLLABORATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"justification\": \"Espaço em manutenção.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.statusLabel").value("Reprovada"));
    }

    @Test
    void rejectWithoutJustificationReturns400() throws Exception {
        for (String body : new String[] {"{}", "{\"justification\": \"\"}", "{\"justification\": \"   \"}"}) {
            mvc.perform(patch("/reservations/{id}/reject", RESERVATION_ID).with(account("COLLABORATOR"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields[0].field").value("justification"));
        }
        mvc.perform(patch("/reservations/{id}/reject", RESERVATION_ID).with(account("COLLABORATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"justification\": \"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void onlyTheCollaboratorRejectsAReservation() throws Exception {
        String body = "{\"justification\": \"Fora do escopo.\"}";
        mvc.perform(patch("/reservations/{id}/reject", RESERVATION_ID).with(account("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/reject", RESERVATION_ID).with(account("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/reject", RESERVATION_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- release (SOL-07, RF043)

    @Test
    void authorConfirmsTheReleaseAndGetsTheFinishedReservation() throws Exception {
        ReservationResponse approved = response();
        when(service.confirmRelease(ACCOUNT_ID, RESERVATION_ID)).thenReturn(new ReservationResponse(approved.id(),
                approved.spaceId(), approved.requesterProfessorId(), approved.requesterName(),
                approved.requesterCenterId(), approved.requesterCenterName(), approved.requestDate(),
                approved.usageDate(), approved.startTime(), approved.endTime(), ReservationStatus.FINISHED,
                "Finalizada"));

        mvc.perform(patch("/reservations/{id}/release", RESERVATION_ID).with(account("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"))
                .andExpect(jsonPath("$.statusLabel").value("Finalizada"));
    }

    @Test
    void someoneElseConfirmingTheReleaseGets422() throws Exception {
        when(service.confirmRelease(ACCOUNT_ID, RESERVATION_ID))
                .thenThrow(new BusinessRuleException("Só o autor da reserva pode confirmar a liberação do espaço."));

        mvc.perform(patch("/reservations/{id}/release", RESERVATION_ID).with(account("USER")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Só o autor da reserva pode confirmar a liberação do espaço."));
    }

    @Test
    void theReleaseIsOfTheUserProfile() throws Exception {
        mvc.perform(patch("/reservations/{id}/release", RESERVATION_ID).with(account("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/release", RESERVATION_ID).with(account("COLLABORATOR")))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/reservations/{id}/release", RESERVATION_ID)).andExpect(status().isUnauthorized());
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
