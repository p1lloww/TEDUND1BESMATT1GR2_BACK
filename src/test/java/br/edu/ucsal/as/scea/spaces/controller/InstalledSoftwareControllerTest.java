package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.spaces.persistence.LicenseType;
import br.edu.ucsal.as.scea.spaces.service.InstalledSoftwareService;
import br.edu.ucsal.as.scea.spaces.service.SpaceActor;
import br.edu.ucsal.as.scea.spaces.service.SpaceActorResolver;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the software of a computer lab (ESP-03): routes, status codes, error format, where
 * the collaborator comes from (the token, RN015) and the Colaborador profile (IDA-03). The service is
 * a mock; the rules are tested in {@code InstalledSoftwareServiceTest} and {@code InstalledSoftwareTest}.
 */
@WebMvcTest(InstalledSoftwareController.class)
@Import(WebSecurityTestConfig.class)
class InstalledSoftwareControllerTest {

    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID SOFTWARE_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID CENTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");
    private static final SpaceActor COLLABORATOR = new SpaceActor(ACCOUNT_ID, CENTER_ID);

    private static final String BODY = """
            {"name": "VS Code", "downloadUrl": "https://code.visualstudio.com/download", "licenseType": "FREE",
             "purpose": "Programação", "subjects": ["Algoritmos", "Banco de Dados"]}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private InstalledSoftwareService service;

    @MockitoBean
    private SpaceActorResolver actors;

    @Test
    void registerReturns201WithTheCollaboratorOfTheToken() throws Exception {
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.register(eq(COLLABORATOR), eq(LAB_ID), any(InstalledSoftwareRequest.class))).thenReturn(response());

        mvc.perform(post("/spaces/{labId}/software", LAB_ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(SOFTWARE_ID.toString()))
                .andExpect(jsonPath("$.computerLabId").value(LAB_ID.toString()))
                .andExpect(jsonPath("$.licenseType").value("FREE"))
                .andExpect(jsonPath("$.subjects[1]").value("Banco de Dados"));
    }

    @Test
    void registerRefusedByTheRulesReturns422() throws Exception {
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.register(eq(COLLABORATOR), eq(LAB_ID), any(InstalledSoftwareRequest.class)))
                .thenThrow(new BusinessRuleException("licenseType",
                        "O tipo do software é obrigatório (Proprietário ou Software Livre)."));

        mvc.perform(post("/spaces/{labId}/software", LAB_ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.fields[0].field").value("licenseType"));
    }

    @Test
    void anUnknownLicenseTypeReturns400() throws Exception {
        mvc.perform(post("/spaces/{labId}/software", LAB_ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("\"FREE\"", "\"SHAREWARE\"")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateUsesTheLabAndTheSoftwareOfTheRoute() throws Exception {
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.update(eq(COLLABORATOR), eq(LAB_ID), eq(SOFTWARE_ID), any(InstalledSoftwareRequest.class)))
                .thenReturn(response());

        mvc.perform(put("/spaces/{labId}/software/{softwareId}", LAB_ID, SOFTWARE_ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("VS Code"));
    }

    @Test
    void updateOfUnknownSoftwareReturns404() throws Exception {
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.update(eq(COLLABORATOR), eq(LAB_ID), eq(SOFTWARE_ID), any(InstalledSoftwareRequest.class)))
                .thenThrow(new ResourceNotFoundException("Software não encontrado."));

        mvc.perform(put("/spaces/{labId}/software/{softwareId}", LAB_ID, SOFTWARE_ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Software não encontrado."));
    }

    @Test
    void listReturnsTheSoftwareOfTheLab() throws Exception {
        when(service.listByLab(LAB_ID)).thenReturn(List.of(response()));

        mvc.perform(get("/spaces/{labId}/software", LAB_ID).with(collaborator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("VS Code"));
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mvc.perform(post("/spaces/{labId}/software", LAB_ID).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service, actors);
    }

    @Test
    void userWithoutCollaboratorProfileReturns403() throws Exception {
        // IDA-03, RN015: only the Colaborador profile keeps the software of the lab.
        mvc.perform(post("/spaces/{labId}/software", LAB_ID).with(account("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(get("/spaces/{labId}/software", LAB_ID).with(account("ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service, actors);
    }

    private static InstalledSoftwareResponse response() {
        return new InstalledSoftwareResponse(SOFTWARE_ID, LAB_ID, "VS Code", "https://code.visualstudio.com/download",
                LicenseType.FREE, "Programação", List.of("Algoritmos", "Banco de Dados"),
                Instant.parse("2026-10-11T12:00:00Z"));
    }

    private static RequestPostProcessor collaborator() {
        return account("USER", "COLLABORATOR");
    }

    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }
}
