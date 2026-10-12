package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.RequestReportService;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * "Minhas solicitações" (RF042, SOL-04): the requests of the logged-in user, space and software, with
 * status and justification. The author comes from the token (D06). Usuário profile (IDA-03).
 */
@RestController
@PreAuthorize(AccessProfiles.USER)
@RequestMapping("/my-requests")
@Tag(name = "Minhas solicitações", description = "Solicitações de espaço e de software do usuário logado (RF042)")
public class MyRequestsController {

    private final RequestReportService service;

    public MyRequestsController(RequestReportService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista as solicitações de espaço e de software do usuário, da mais recente para a mais "
            + "antiga, com status e justificativa da reprovação")
    public List<MyRequestResponse> myRequests(@AuthenticationPrincipal Jwt token) {
        return service.myRequests(UUID.fromString(token.getSubject()));
    }
}
