package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.ComputerTypeService;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerTypeResponse;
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

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the computer type list (ESP-02): routes, status codes, validation and profiles. The
 * administrator keeps the list; the collaborator only reads it (IDA-03). The service is a mock; the
 * rules are tested in {@code ComputerTypeServiceTest}.
 */
@WebMvcTest(ComputerTypeController.class)
@Import(WebSecurityTestConfig.class)
class ComputerTypeControllerTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ComputerTypeService service;

    // ---------------------------------------------------------------- list

    @Test
    void administratorListsTheTypes() throws Exception {
        when(service.search(null)).thenReturn(List.of(
                new ComputerTypeResponse(ID, "Desktop", SpaceStatus.ACTIVE),
                new ComputerTypeResponse(UUID.randomUUID(), "Thin client", SpaceStatus.INACTIVE)));

        mvc.perform(get("/computer-types").with(account("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].status").value("INACTIVE"));
    }

    @Test
    void collaboratorListsTheActiveTypesForTheLabForm() throws Exception {
        when(service.search(SpaceStatus.ACTIVE)).thenReturn(List.of(
                new ComputerTypeResponse(ID, "Desktop", SpaceStatus.ACTIVE)));

        mvc.perform(get("/computer-types").with(account("USER", "COLLABORATOR")).param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Desktop"));
    }

    @Test
    void userWithoutCollaboratorProfileCannotList() throws Exception {
        mvc.perform(get("/computer-types").with(account("USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- create

    @Test
    void createReturns201WithTheAccountOfTheToken() throws Exception {
        when(service.create(ACCOUNT_ID, "Workstation"))
                .thenReturn(new ComputerTypeResponse(ID, "Workstation", SpaceStatus.ACTIVE));

        mvc.perform(post("/computer-types").with(account("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Workstation\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createRequiresTheName() throws Exception {
        mvc.perform(post("/computer-types").with(account("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("name"));
        verifyNoInteractions(service);
    }

    @Test
    void createWithAnExistingNameReturns409() throws Exception {
        when(service.create(ACCOUNT_ID, "Desktop"))
                .thenThrow(new ConflictException("name", "Já existe um tipo de computador com este nome."));

        mvc.perform(post("/computer-types").with(account("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Desktop\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe um tipo de computador com este nome."));
    }

    @Test
    void collaboratorCannotChangeTheList() throws Exception {
        // IDA-03: the collaborator picks a type for the lab, but only the administrator keeps the list.
        mvc.perform(post("/computer-types").with(account("USER", "COLLABORATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Workstation\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Acesso negado"));
        mvc.perform(patch("/computer-types/{id}/deactivate", ID).with(account("USER", "COLLABORATOR")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void createWithoutTokenReturns401() throws Exception {
        mvc.perform(post("/computer-types").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Workstation\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Não autenticado"));
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- deactivate

    @Test
    void deactivateReturnsTheInactiveType() throws Exception {
        when(service.deactivate(ACCOUNT_ID, ID)).thenReturn(new ComputerTypeResponse(ID, "Desktop", SpaceStatus.INACTIVE));

        mvc.perform(patch("/computer-types/{id}/deactivate", ID).with(account("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    // ---------------------------------------------------------------- helpers

    /** A valid token of the account, with the given profiles, as the JWT converter of IDA-02 builds it. */
    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }
}
