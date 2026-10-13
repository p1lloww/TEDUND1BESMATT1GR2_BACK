package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.SoftwareRequestService;
import br.edu.ucsal.as.scea.requests.service.dto.RejectRequest;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestInput;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestResponse;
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

import java.util.UUID;

/** HTTP endpoints used by the author and by the collaborator who handles the request (SOL-09, SOL-10). */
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

    @GetMapping("/pending")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Lista solicitações de software pendentes dos laboratórios do CA do colaborador")
    public PageResponse<SoftwareRequestResponse> listPending(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) int page,
            @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return service.listPending(UUID.fromString(token.getSubject()), page, size);
    }

    @GetMapping("/approved")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Lista solicitações de software aprovadas dos laboratórios do CA do colaborador, "
            + "que aguardam o registro da instalação")
    public PageResponse<SoftwareRequestResponse> listApproved(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) int page,
            @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return service.listApproved(UUID.fromString(token.getSubject()), page, size);
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Aprova uma solicitação Pendente de um laboratório do CA do colaborador")
    public SoftwareRequestResponse approve(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.approve(UUID.fromString(token.getSubject()), id);
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Reprova uma solicitação Pendente de um laboratório do CA do colaborador; a "
            + "justificativa é obrigatória e aparece para o solicitante")
    public SoftwareRequestResponse reject(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                          @Valid @RequestBody RejectRequest request) {
        return service.reject(UUID.fromString(token.getSubject()), id, request.justification());
    }

    @PatchMapping("/{id}/install")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Registra a conclusão de uma solicitação Aprovada e inclui os itens no inventário")
    public SoftwareRequestResponse install(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.install(UUID.fromString(token.getSubject()), id);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Mostra uma solicitação de autoria do usuário, com os itens (404 se for de outro autor)")
    public SoftwareRequestResponse get(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return service.get(UUID.fromString(token.getSubject()), id);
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
