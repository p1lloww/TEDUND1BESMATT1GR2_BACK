package br.edu.ucsal.as.scea.identity.controller;

import br.edu.ucsal.as.scea.identity.service.AuthService;
import br.edu.ucsal.as.scea.identity.service.dto.LoginRequest;
import br.edu.ucsal.as.scea.identity.service.dto.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login endpoint (IDA-02, RF001). The only route open without a token (RNF011).
 *
 * <p>Only translates HTTP to the service: the checks are in {@link AuthService} (RNF022).
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login com e-mail e senha (RF001)")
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
}
