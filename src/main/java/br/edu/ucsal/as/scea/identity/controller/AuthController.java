package br.edu.ucsal.as.scea.identity.controller;

import br.edu.ucsal.as.scea.identity.service.AuthService;
import br.edu.ucsal.as.scea.identity.service.dto.LoginRequest;
import br.edu.ucsal.as.scea.identity.service.dto.LoginResponse;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Login (IDA-02, RF001) and logout (IDA-04, RF003). The login is the only route open without a
 * token (RNF011); the logout needs the token it ends.
 *
 * <p>Only translates HTTP to the service: the checks are in {@link AuthService} (RNF022).
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login com e-mail e senha (RF001) e logout (RF003)")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica com e-mail e senha e devolve o token JWT e os perfis da conta")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    /**
     * Ends the session: every token of the account stops working on the server (RF003, IDA-04).
     * The account comes from the token ({@code sub}), never from the request body.
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AccessProfiles.AUTHENTICATED)
    @Operation(summary = "Encerra a sessão: invalida no servidor todos os tokens da conta logada")
    public void logout(@AuthenticationPrincipal Jwt token) {
        service.logout(UUID.fromString(token.getSubject()));
    }
}
