package br.edu.ucsal.as.scea.academic.controller;

import br.edu.ucsal.as.scea.academic.persistence.RegistrationStatus;
import br.edu.ucsal.as.scea.academic.service.ShiftService;
import br.edu.ucsal.as.scea.academic.service.dto.CreateShiftRequest;
import br.edu.ucsal.as.scea.academic.service.dto.ShiftResponse;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP layer of the shift list (EST-03). */
@WebMvcTest(ShiftController.class)
@Import(WebSecurityTestConfig.class)
@WithMockUser(roles = "ADMIN")
class ShiftControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ShiftService service;

    @Test
    void searchReturnsTheActiveShifts() throws Exception {
        when(service.search(RegistrationStatus.ACTIVE)).thenReturn(List.of(
                new ShiftResponse(UUID.randomUUID(), "Matutino", RegistrationStatus.ACTIVE)));

        mvc.perform(get("/shifts").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Matutino"));
    }

    @Test
    void createReturns201() throws Exception {
        when(service.create(new CreateShiftRequest("Integral")))
                .thenReturn(new ShiftResponse(UUID.randomUUID(), "Integral", RegistrationStatus.ACTIVE));

        mvc.perform(post("/shifts").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Integral\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Integral"));
    }

    @Test
    void createRequiresName() throws Exception {
        mvc.perform(post("/shifts").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("name"));
        verifyNoInteractions(service);
    }
}
