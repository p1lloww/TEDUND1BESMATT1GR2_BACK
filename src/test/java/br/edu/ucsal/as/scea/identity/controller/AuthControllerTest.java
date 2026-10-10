package br.edu.ucsal.as.scea.identity.controller;

import br.edu.ucsal.as.scea.identity.service.AuthService;
import br.edu.ucsal.as.scea.identity.service.dto.LoginRequest;
import br.edu.ucsal.as.scea.identity.service.dto.LoginResponse;
import br.edu.ucsal.as.scea.shared.exception.UnauthenticatedException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the login (IDA-02) and the logout (IDA-04): route open without a token, status codes, validation and error
 * format. The service is a mock; its rules are tested in {@code AuthServiceTest}.
 */
@WebMvcTest(AuthController.class)
@Import(WebSecurityTestConfig.class)
class AuthControllerTest {

    private static final String BODY = """
            {"email": "fulano@ucsal.br", "password": "senha-secreta-123"}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuthService service;

    @Test
    void loginReturns200WithTokenAndRolesWithoutAnyToken() throws Exception {
        when(service.login(any())).thenReturn(new LoginResponse("jwt-value", "Bearer",
                OffsetDateTime.parse("2026-10-08T10:00:00-03:00"), List.of("COLLABORATOR", "USER")));

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-value"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresAt").value("2026-10-08T10:00:00-03:00"))
                .andExpect(jsonPath("$.roles[0]").value("COLLABORATOR"))
                .andExpect(jsonPath("$.roles[1]").value("USER"));
    }

    @Test
    void invalidCredentialsReturn401WithTheGenericMessage() throws Exception {
        when(service.login(any())).thenThrow(new UnauthenticatedException("E-mail ou senha inválidos."));

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Não autenticado"))
                .andExpect(jsonPath("$.message").value("E-mail ou senha inválidos."))
                .andExpect(jsonPath("$.path").value("/auth/login"));
    }

    @Test
    void missingOrInvalidFieldsReturn400WithoutCallingTheService() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "nao-e-email", "password": "   "}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("email")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("password")));
        verifyNoInteractions(service);
    }

    @Test
    void passwordArrivesExactlyAsTypedWhileTheEmailIsSanitized() throws Exception {
        when(service.login(any())).thenReturn(new LoginResponse("jwt", "Bearer", OffsetDateTime.now(), List.of()));

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "  fulano@ucsal.br ", "password": " com espaços "}"""))
                .andExpect(status().isOk());

        ArgumentCaptor<LoginRequest> sent = ArgumentCaptor.forClass(LoginRequest.class);
        verify(service).login(sent.capture());
        assertThat(sent.getValue().email()).isEqualTo("fulano@ucsal.br");
        assertThat(sent.getValue().password()).isEqualTo(" com espaços ");
    }

    @Test
    void staleTokenSentWithTheLoginDoesNotBlockIt() throws Exception {
        when(service.login(any())).thenReturn(new LoginResponse("jwt", "Bearer", OffsetDateTime.now(), List.of()));

        // The test decoder refuses every token, like an expired one would be.
        mvc.perform(post("/auth/login").header(HttpHeaders.AUTHORIZATION, "Bearer token-expirado")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
    }

    @Test
    void invalidTokenOnAnotherRouteIsRefusedByTheFilterWithApiError() throws Exception {
        mvc.perform(post("/qualquer-rota").header(HttpHeaders.AUTHORIZATION, "Bearer token-adulterado"))
                .andExpect(status().isUnauthorized())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string(HttpHeaders.WWW_AUTHENTICATE, org.hamcrest.Matchers.startsWith("Bearer")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Não autenticado"))
                .andExpect(jsonPath("$.message").value("Autenticação necessária. Faça login novamente."))
                .andExpect(jsonPath("$.path").value("/qualquer-rota"));
    }

    // ---------------------------------------------------------------- logout (IDA-04)

    @Test
    void logoutReturns204AndEndsTheSessionOfTheTokenAccount() throws Exception {
        UUID accountId = UUID.randomUUID();

        mvc.perform(post("/auth/logout").with(jwt().jwt(token -> token.subject(accountId.toString()))))
                .andExpect(status().isNoContent());

        verify(service).logout(accountId);
    }

    @Test
    void logoutWithoutTokenReturns401() throws Exception {
        mvc.perform(post("/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(service);
    }
}
