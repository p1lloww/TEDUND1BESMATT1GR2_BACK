package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;
import br.edu.ucsal.as.scea.requests.service.SoftwareRequestService;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareItemResponse;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestInput;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestResponse;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP contract and authorization of SOL-09. */
@WebMvcTest(SoftwareRequestController.class)
@Import(WebSecurityTestConfig.class)
class SoftwareRequestControllerTest {

    private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-000000000009");
    private static final UUID REQUEST_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID LAB = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID PROFESSOR = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID CENTER = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static final String BODY = """
            {"computerLabId":"%s","items":[{"softwareName":"VS Code",
            "downloadUrl":"https://code.visualstudio.com/download","licenseType":"FREE",
            "purpose":"Aulas de programação"}]}""".formatted(LAB);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SoftwareRequestService service;

    @Test
    void createReturns201AndUsesTheAuthenticatedAccount() throws Exception {
        when(service.create(eq(ACCOUNT), any())).thenReturn(response(SoftwareRequestStatus.PENDING));

        mvc.perform(post("/software-requests").with(user()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(REQUEST_ID.toString()))
                .andExpect(jsonPath("$.requesterName").value("Ana Souza"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.items[0].licenseType").value("FREE"));

        ArgumentCaptor<SoftwareRequestInput> input = ArgumentCaptor.forClass(SoftwareRequestInput.class);
        verify(service).create(eq(ACCOUNT), input.capture());
        assertThat(input.getValue().items()).singleElement()
                .extracting(item -> item.softwareName()).isEqualTo("VS Code");
    }

    @Test
    void getReturnsTheRequestOfTheAuthenticatedAccountWithTheItems() throws Exception {
        when(service.get(ACCOUNT, REQUEST_ID)).thenReturn(response(SoftwareRequestStatus.PENDING));

        mvc.perform(get("/software-requests/{id}", REQUEST_ID).with(user()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(REQUEST_ID.toString()))
                .andExpect(jsonPath("$.computerLabId").value(LAB.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.items[0].softwareName").value("VS Code"))
                .andExpect(jsonPath("$.items[0].licenseType").value("FREE"))
                .andExpect(jsonPath("$.items[0].purpose").value("Aulas de programação"));
    }

    @Test
    void getOfAnotherAuthorReturns404AndWithoutTheUserProfileIsRefused() throws Exception {
        when(service.get(ACCOUNT, REQUEST_ID))
                .thenThrow(new ResourceNotFoundException("Solicitação de software não encontrada."));

        mvc.perform(get("/software-requests/{id}", REQUEST_ID).with(user()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Solicitação de software não encontrada."));
        mvc.perform(get("/software-requests/{id}", REQUEST_ID))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/software-requests/{id}", REQUEST_ID).with(admin()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/software-requests/{id}", REQUEST_ID).with(collaborator()))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateAndCancelUseTheIdAndAuthenticatedAccount() throws Exception {
        when(service.update(eq(ACCOUNT), eq(REQUEST_ID), any()))
                .thenReturn(response(SoftwareRequestStatus.PENDING));
        when(service.cancel(ACCOUNT, REQUEST_ID)).thenReturn(response(SoftwareRequestStatus.CANCELED));

        mvc.perform(put("/software-requests/{id}", REQUEST_ID).with(user())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mvc.perform(patch("/software-requests/{id}/cancel", REQUEST_ID).with(user()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        verify(service).update(eq(ACCOUNT), eq(REQUEST_ID), any());
        verify(service).cancel(ACCOUNT, REQUEST_ID);
    }

    @Test
    void validatesRequiredLabItemsAndItemFields() throws Exception {
        mvc.perform(post("/software-requests").with(user()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"softwareName\":\"\",\"downloadUrl\":\"\",\"purpose\":\"\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("computerLabId")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("items[0].licenseType")));
        verifyNoInteractions(service);
    }

    @Test
    void requesterFieldsCannotBeChosenInTheBody() throws Exception {
        String body = BODY.substring(0, BODY.length() - 1)
                + ",\"requesterProfessorId\":\"" + UUID.randomUUID() + "\"}";

        mvc.perform(post("/software-requests").with(user()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void withoutTokenReturns401AndWrongProfileReturns403() throws Exception {
        mvc.perform(post("/software-requests").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/software-requests").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void collaboratorListsApprovesAndCompletesSoftwareRequests() throws Exception {
        when(service.listPending(ACCOUNT, 0, 20))
                .thenReturn(new PageResponse<>(List.of(response(SoftwareRequestStatus.PENDING)), 0, 20, 1, 1));
        when(service.approve(ACCOUNT, REQUEST_ID)).thenReturn(response(SoftwareRequestStatus.APPROVED));
        when(service.install(ACCOUNT, REQUEST_ID)).thenReturn(response(SoftwareRequestStatus.INSTALLED));

        mvc.perform(get("/software-requests/pending").with(collaborator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("PENDING"));
        mvc.perform(patch("/software-requests/{id}/approve", REQUEST_ID).with(collaborator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(patch("/software-requests/{id}/install", REQUEST_ID).with(collaborator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INSTALLED"));

        verify(service).listPending(ACCOUNT, 0, 20);
        verify(service).approve(ACCOUNT, REQUEST_ID);
        verify(service).install(ACCOUNT, REQUEST_ID);
    }

    @Test
    void collaboratorListsApprovedRequestsWaitingForInstallation() throws Exception {
        when(service.listApproved(ACCOUNT, 1, 10))
                .thenReturn(new PageResponse<>(List.of(response(SoftwareRequestStatus.APPROVED)), 1, 10, 11, 2));

        mvc.perform(get("/software-requests/approved").with(collaborator())
                        .param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("APPROVED"))
                .andExpect(jsonPath("$.totalElements").value(11));

        verify(service).listApproved(ACCOUNT, 1, 10);
    }

    @Test
    void collaboratorEndpointsRejectUserAndInvalidPageSize() throws Exception {
        mvc.perform(get("/software-requests/pending").with(user())).andExpect(status().isForbidden());
        mvc.perform(get("/software-requests/approved").with(user())).andExpect(status().isForbidden());
        mvc.perform(get("/software-requests/approved").with(collaborator()).param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/software-requests/pending").with(collaborator()).param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/software-requests/{id}/approve", REQUEST_ID).with(user()))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/software-requests/{id}/install", REQUEST_ID).with(user()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- reject (SOL-06, RF035, RN021)

    @Test
    void collaboratorRejectsWithJustification() throws Exception {
        when(service.reject(ACCOUNT, REQUEST_ID, "Licença não disponível."))
                .thenReturn(response(SoftwareRequestStatus.REJECTED));

        mvc.perform(patch("/software-requests/{id}/reject", REQUEST_ID).with(collaborator())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"justification\": \"Licença não disponível.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.statusLabel").value("Reprovada"));
    }

    @Test
    void rejectWithoutJustificationReturns400() throws Exception {
        for (String body : new String[] {"{}", "{\"justification\": \"   \"}"}) {
            mvc.perform(patch("/software-requests/{id}/reject", REQUEST_ID).with(collaborator())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields[0].field").value("justification"));
        }
        verifyNoInteractions(service);
    }

    @Test
    void onlyTheCollaboratorRejectsASoftwareRequest() throws Exception {
        String body = "{\"justification\": \"Fora do escopo.\"}";
        mvc.perform(patch("/software-requests/{id}/reject", REQUEST_ID).with(user())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/software-requests/{id}/reject", REQUEST_ID).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    private static RequestPostProcessor user() {
        return jwt().jwt(token -> token.subject(ACCOUNT.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    private static RequestPostProcessor admin() {
        return jwt().jwt(token -> token.subject(ACCOUNT.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static RequestPostProcessor collaborator() {
        return jwt().jwt(token -> token.subject(ACCOUNT.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_COLLABORATOR"));
    }

    private static SoftwareRequestResponse response(SoftwareRequestStatus status) {
        return new SoftwareRequestResponse(REQUEST_ID, LAB, PROFESSOR, "Ana Souza", CENTER, "CCET",
                LocalDate.of(2026, 10, 12), status, status.label(),
                List.of(new SoftwareItemResponse(UUID.randomUUID(), "VS Code",
                        "https://code.visualstudio.com/download", LicenseType.FREE,
                        "Aulas de programação")));
    }
}
