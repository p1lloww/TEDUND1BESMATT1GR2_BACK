package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.SoftwareRequestService;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestInput;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestResponse;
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

/** HTTP endpoints used by the author of a software installation request (SOL-09). */
@RestController
@PreAuthorize(AccessProfiles.USER)
@RequestMapping("/software-requests")
@Tag(name = "Solicitação de software",
        description = "Cadastro, edição e cancelamento pelo usuário (RF044 a RF046)")
public class SoftwareRequestController {

    private final SoftwareRequestService service;

    public SoftwareRequestController(SoftwareRequestService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Solicita softwares para um laboratório de informática ativo da IES do usuário")
    public SoftwareRequestResponse create(@AuthenticationPrincipal Jwt token,
                                          @Valid @RequestBody SoftwareRequestInput request) {
        return service.create(UUID.fromString(token.getSubject()), request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita uma solicitação pendente de autoria do usuário")
    public SoftwareRequestResponse update(@AuthenticationPrincipal Jwt token,
                                          @PathVariable UUID id,
                                          @Valid @RequestBody SoftwareRequestInput request) {
        return service.update(UUID.fromString(token.getSubject()), id, request);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancela uma solicitação pendente de autoria do usuário")
    public SoftwareRequestResponse cancel(@AuthenticationPrincipal Jwt token,
                                          @PathVariable UUID id) {
        return service.cancel(UUID.fromString(token.getSubject()), id);
    }
}
