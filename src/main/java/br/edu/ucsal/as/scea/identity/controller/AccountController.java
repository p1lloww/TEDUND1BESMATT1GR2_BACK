package br.edu.ucsal.as.scea.identity.controller;

import br.edu.ucsal.as.scea.identity.persistence.Role;
import br.edu.ucsal.as.scea.identity.service.AccountRolesService;
import br.edu.ucsal.as.scea.identity.service.dto.AccountRolesResponse;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST endpoints of the profiles of an account (IDA-05, RF019).
 *
 * <p>Only translates HTTP to the service: the rules are in {@link AccountRolesService} and in the
 * entity (RNF022, D24). There is no DELETE (D07): revoking is a PATCH, like the deactivations.
 * Administrator only (IDA-03, RNF010).
 */
@RestController
@PreAuthorize(AccessProfiles.ADMIN)
@RequestMapping("/accounts")
@Tag(name = "Conta e perfis", description = "Atribuir e revogar os perfis de acesso das contas (RF019)")
public class AccountController {

    private final AccountRolesService service;

    public AccountController(AccountRolesService service) {
        this.service = service;
    }

    @PutMapping("/{id}/roles/{role}")
    @Operation(summary = "Atribui um perfil (ADMIN, COLLABORATOR ou USER) à conta. O Colaborador é sempre "
            + "atribuído à mão; conta sem docente só pode ser Administrador")
    public AccountRolesResponse grant(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                      @PathVariable Role role) {
        return service.grant(administrator(token), id, role);
    }

    @PatchMapping("/{id}/roles/{role}/revoke")
    @Operation(summary = "Retira um perfil da conta e encerra as sessões dela. Não deixa o sistema sem "
            + "administrador ativo, nem o docente sem o perfil Usuário")
    public AccountRolesResponse revoke(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                       @PathVariable Role role) {
        return service.revoke(administrator(token), id, role);
    }

    /** The token subject is the account id (IDA-02); the filter already refused requests without token. */
    private static UUID administrator(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
