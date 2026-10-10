package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.ComputerTypeService;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerTypeResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateComputerTypeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints of the configurable list of computer types (ESP-02, RF026, D04). There is no
 * DELETE (D07). The administrator keeps the list; the collaborator reads it to pick the type of the
 * lab of their CA. The account in the audit log comes from the token ({@code sub}).
 */
@RestController
@PreAuthorize(AccessProfiles.ADMIN)
@RequestMapping("/computer-types")
@Tag(name = "Tipo de computador", description = "Lista configurável de tipos de computador dos laboratórios (RF026)")
public class ComputerTypeController {

    private final ComputerTypeService service;

    public ComputerTypeController(ComputerTypeService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(AccessProfiles.ADMIN_OR_COLLABORATOR)
    @Operation(summary = "Lista os tipos de computador; o formulário do laboratório usa status=ACTIVE")
    public List<ComputerTypeResponse> search(@RequestParam(required = false) SpaceStatus status) {
        return service.search(status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Acrescenta um tipo de computador à lista")
    public ComputerTypeResponse create(@AuthenticationPrincipal Jwt token,
                                       @Valid @RequestBody CreateComputerTypeRequest request) {
        return service.create(accountId(token), request.name());
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Inativa um tipo: novos laboratórios não podem escolhê-lo, os atuais continuam com ele")
    public ComputerTypeResponse deactivate(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.deactivate(accountId(token), id);
    }

    /** The token subject is the account id (IDA-02). */
    private static UUID accountId(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
