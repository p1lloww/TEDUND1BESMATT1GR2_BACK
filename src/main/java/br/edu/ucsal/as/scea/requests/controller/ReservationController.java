package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.ReservationService;
import br.edu.ucsal.as.scea.requests.service.dto.AvailabilityResponse;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.RejectRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.requests.service.dto.UpdateReservationRequest;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * REST endpoints of availability and space reservation requests (SOL-02 to SOL-08, RF038 to RF041).
 *
 * <p>Only translates HTTP to service calls: rules and validations are in {@link ReservationService}
 * and in the entity (RNF022, D24). The requester comes from the token, never from the body (D06).
 * There is no DELETE (D07): cancelling is a PATCH and the request stays as Cancelada. The routes are
 * of the Usuário profile (IDA-03), except the pending list and the review, of the Colaborador (RF030,
 * RF031, RN015); without
 * a token the filter refuses with 401.
 */
@RestController
@PreAuthorize(AccessProfiles.USER)
@RequestMapping("/reservations")
@Tag(name = "Solicitação de reserva", description = "Reservas de espaço solicitadas pelo usuário (RF039 a RF043)")
public class ReservationController {

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Solicita a reserva de um espaço da IES do usuário; solicitante, CA e data vêm da conta logada")
    public ReservationResponse create(@AuthenticationPrincipal Jwt token,
                                      @Valid @RequestBody CreateReservationRequest request) {
        return service.create(account(token), request);
    }

    @GetMapping("/availability")
    @Operation(summary = "Informa se um espaço ativo da IES do usuário está disponível na data e faixa de horário")
    public AvailabilityResponse availability(
            @AuthenticationPrincipal Jwt token,
            @RequestParam UUID spaceId,
            @RequestParam LocalDate date,
            @RequestParam LocalTime startTime,
            @RequestParam LocalTime endTime) {
        return service.availability(account(token), spaceId, date, startTime, endTime);
    }

    @GetMapping("/pending")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Lista as solicitações pendentes dos espaços do CA do colaborador, da data de uso mais "
            + "próxima para a mais distante (RF030); o CA vem da conta logada")
    public PageResponse<ReservationResponse> listPending(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) int page,
            @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return service.listPending(account(token), page, size);
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Aprova uma solicitação Pendente de espaço do CA do colaborador, se não houver reserva "
            + "aprovada sobreposta no mesmo espaço e data (início fechado, fim aberto); 409 se houver")
    public ReservationResponse approve(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.approve(account(token), id);
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Reprova uma solicitação Pendente de espaço do CA do colaborador; a justificativa é "
            + "obrigatória e aparece para o solicitante")
    public ReservationResponse reject(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                      @Valid @RequestBody RejectRequest request) {
        return service.reject(account(token), id, request.justification());
    }

    @PatchMapping("/{id}/release")
    @Operation(summary = "O autor confirma a liberação de uma reserva Aprovada: ela vira Finalizada e o "
            + "período volta a ficar disponível")
    public ReservationResponse confirmRelease(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.confirmRelease(account(token), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita espaço, data e horários de uma solicitação Pendente do próprio usuário")
    public ReservationResponse update(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                      @Valid @RequestBody UpdateReservationRequest request) {
        return service.update(account(token), id, request);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancela uma solicitação Pendente do próprio usuário (fica registrada como Cancelada)")
    public ReservationResponse cancel(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.cancel(account(token), id);
    }

    /** The token subject is the account id (IDA-02). */
    private static UUID account(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
