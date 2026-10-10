package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;
import br.edu.ucsal.as.scea.spaces.service.SpaceActor;
import br.edu.ucsal.as.scea.spaces.service.SpaceActorResolver;
import br.edu.ucsal.as.scea.spaces.service.SpaceService;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerLabResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceResponse;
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

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the academic space (ESP-01): routes, status codes, validation, error format and
 * where the collaborator comes from (the token, RN015), and the Colaborador profile (IDA-03). The services are mocks; the rules are
 * tested in {@code SpaceServiceTest}.
 */
@WebMvcTest(SpaceController.class)
@Import(WebSecurityTestConfig.class)
class SpaceControllerTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID CENTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000009");
    private static final SpaceActor COLLABORATOR = new SpaceActor(ACCOUNT_ID, CENTER_ID);

    private static final String CREATE_BODY = """
            {"academicCenterId": "%s", "acronym": "LAB-01", "name": "Laboratório 1", "type": "LABORATORY",
             "capacity": 30, "location": "Bloco A"}""".formatted(CENTER_ID);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SpaceService service;

    @MockitoBean
    private SpaceActorResolver actors;

    // ---------------------------------------------------------------- create

    @Test
    void createReturns201WithTheSpaceOfTheLoggedInCollaborator() throws Exception {
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.create(eq(COLLABORATOR), any(CreateSpaceRequest.class))).thenReturn(response());

        mvc.perform(post("/spaces").with(collaborator()).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createWithoutTokenReturns401() throws Exception {
        mvc.perform(post("/spaces").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Não autenticado"));
        verifyNoInteractions(service, actors);
    }

    @Test
    void userWithoutCollaboratorProfileReturns403() throws Exception {
        // IDA-03, RN015: only the Colaborador profile keeps spaces; the back refuses on its own.
        mvc.perform(post("/spaces").with(account("USER")).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Acesso negado"));
        mvc.perform(get("/spaces").with(account("ADMIN")).param("centerId", CENTER_ID.toString()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service, actors);
    }

    @Test
    void createValidatesTheBody() throws Exception {
        mvc.perform(post("/spaces").with(collaborator()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"acronym": " ", "name": "Laboratório 1", "capacity": 0, "location": "Bloco A"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("academicCenterId")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("acronym")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("type")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("capacity")));
        verifyNoInteractions(service);
    }

    @Test
    void createInAnotherCenterReturns422() throws Exception {
        // RN015: the service compares the CA of the body with the CA of the collaborator.
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.create(eq(COLLABORATOR), any(CreateSpaceRequest.class))).thenThrow(new BusinessRuleException(
                "academicCenterId", "O colaborador só mantém espaços do centro acadêmico ao qual está vinculado."));

        mvc.perform(post("/spaces").with(collaborator()).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message")
                        .value("O colaborador só mantém espaços do centro acadêmico ao qual está vinculado."));
    }

    // ---------------------------------------------------------------- update and deactivate

    @Test
    void updateDoesNotAcceptTheType() throws Exception {
        // D29: the type is fixed after registration.
        mvc.perform(put("/spaces/{id}", ID).with(collaborator()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"acronym": "LAB-01", "name": "Laboratório 1", "type": "ROOM", "capacity": 30,
                         "location": "Bloco A"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("type"));
        verifyNoInteractions(service);
    }

    @Test
    void updateDoesNotAcceptTheCenter() throws Exception {
        // RN013: the CA is fixed after registration.
        mvc.perform(put("/spaces/{id}", ID).with(collaborator()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"academicCenterId": "%s", "acronym": "LAB-01", "name": "Laboratório 1", "capacity": 30,
                         "location": "Bloco A"}""".formatted(CENTER_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("academicCenterId"));
        verifyNoInteractions(service);
    }

    @Test
    void deactivateRequiresTheReason() throws Exception {
        mvc.perform(patch("/spaces/{id}/deactivate", ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("reason"));
        verifyNoInteractions(service);
    }

    @Test
    void deactivateReturnsTheInactiveSpace() throws Exception {
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.deactivate(COLLABORATOR, ID, "Manutenção")).thenReturn(new SpaceResponse(ID, CENTER_ID,
                "LAB-01", "Laboratório 1", SpaceType.LABORATORY, null, 30, "Bloco A", LocalDate.of(2026, 10, 9),
                SpaceStatus.INACTIVE, "Manutenção"));

        mvc.perform(patch("/spaces/{id}/deactivate", ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"Manutenção\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"))
                .andExpect(jsonPath("$.inactivationReason").value("Manutenção"));
    }

    // ---------------------------------------------------------------- queries

    @Test
    void listRequiresTheCenter() throws Exception {
        mvc.perform(get("/spaces").with(collaborator()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void listReturnsTheSpacesOfTheCenter() throws Exception {
        when(service.listByCenter(CENTER_ID)).thenReturn(List.of(response()));

        mvc.perform(get("/spaces").with(collaborator()).param("centerId", CENTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].acronym").value("LAB-01"));
    }

    @Test
    void getUnknownSpaceReturns404() throws Exception {
        when(service.get(ID)).thenThrow(new ResourceNotFoundException("Espaço não encontrado."));

        mvc.perform(get("/spaces/{id}", ID).with(collaborator()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Espaço não encontrado."));
    }

    // ---------------------------------------------------------------- computer lab (ESP-02)

    @Test
    void setComputerTypeMarksTheLabWithTheCollaboratorOfTheToken() throws Exception {
        UUID typeId = UUID.randomUUID();
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.setComputerType(COLLABORATOR, ID, typeId)).thenReturn(new ComputerLabResponse(ID, typeId, "Desktop"));

        mvc.perform(put("/spaces/{id}/computer-lab", ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"computerTypeId\": \"%s\"}".formatted(typeId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spaceId").value(ID.toString()))
                .andExpect(jsonPath("$.computerTypeName").value("Desktop"));
    }

    @Test
    void setComputerTypeRequiresTheType() throws Exception {
        // RF026: the computer type is required for the computer lab.
        mvc.perform(put("/spaces/{id}/computer-lab", ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("computerTypeId"));
        verifyNoInteractions(service);
    }

    @Test
    void setComputerTypeOfARoomReturns422() throws Exception {
        // RN014: only a LABORATORY space can be a computer lab.
        UUID typeId = UUID.randomUUID();
        when(actors.resolve(ACCOUNT_ID)).thenReturn(COLLABORATOR);
        when(service.setComputerType(COLLABORATOR, ID, typeId)).thenThrow(new BusinessRuleException(
                "type", "Só espaço do tipo laboratório pode ser laboratório de informática."));

        mvc.perform(put("/spaces/{id}/computer-lab", ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"computerTypeId\": \"%s\"}".formatted(typeId)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Só espaço do tipo laboratório pode ser laboratório de informática."));
    }

    @Test
    void computerLabOfASpaceThatIsNotOneReturns404() throws Exception {
        when(service.computerLab(ID)).thenThrow(new ResourceNotFoundException("O espaço não é laboratório de informática."));

        mvc.perform(get("/spaces/{id}/computer-lab", ID).with(collaborator()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("O espaço não é laboratório de informática."));
    }

    @Test
    void userWithoutCollaboratorProfileCannotSetTheComputerType() throws Exception {
        mvc.perform(put("/spaces/{id}/computer-lab", ID).with(account("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"computerTypeId\": \"%s\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service, actors);
    }

    // ---------------------------------------------------------------- helpers

    private static RequestPostProcessor collaborator() {
        return account("USER", "COLLABORATOR");
    }

    /** A valid token of the account, with the given profiles, as the JWT converter of IDA-02 builds it. */
    private static RequestPostProcessor account(String... roles) {
        return jwt().jwt(token -> token.subject(ACCOUNT_ID.toString()))
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toArray(GrantedAuthority[]::new));
    }

    private static SpaceResponse response() {
        return new SpaceResponse(ID, CENTER_ID, "LAB-01", "Laboratório 1", SpaceType.LABORATORY, null, 30,
                "Bloco A", LocalDate.of(2026, 10, 9), SpaceStatus.ACTIVE, null);
    }
}
