package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.ReservationService;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.requests.service.dto.UpdateReservationRequest;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST endpoints of the space reservation request made by the user (SOL-02, SOL-03, RF039 to RF041).
 *
 * <p>Only translates HTTP to service calls: rules and validations are in {@link ReservationService}
 * and in the entity (RNF022, D24). The requester comes from the token, never from the body (D06).
 * There is no DELETE (D07): cancelling is a PATCH and the request stays as Cancelada. Every route is
 * of the Usuário profile (IDA-03); without a token the filter refuses with 401.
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
