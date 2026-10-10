package br.edu.ucsal.as.scea.academic.controller;

import br.edu.ucsal.as.scea.academic.persistence.RegistrationStatus;
import br.edu.ucsal.as.scea.academic.service.CourseService;
import br.edu.ucsal.as.scea.academic.service.dto.CourseResponse;
import br.edu.ucsal.as.scea.academic.service.dto.CreateCourseRequest;
import br.edu.ucsal.as.scea.academic.service.dto.ShiftResponse;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.security.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP layer of the course (EST-03): routes, status codes, validation and error format.
 * The service is a mock; its rules are tested in {@code CourseServiceTest}.
 */
@WebMvcTest(CourseController.class)
@Import(WebSecurityTestConfig.class)
@WithMockUser(roles = "ADMIN")
class CourseControllerTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID CENTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID SHIFT_ID = UUID.fromString("7c1e3a52-0b7e-4c51-9a77-2f1d6a0e0001");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CourseService service;

    @Test
    void createReturns201WithTheCourse() throws Exception {
        when(service.create(any(CreateCourseRequest.class))).thenReturn(response());

        mvc.perform(post("/courses").contentType(MediaType.APPLICATION_JSON).content("""
                        {"centerId": "%s", "acronym": "ESW", "description": "Engenharia de Software",
                         "shiftIds": ["%s"]}""".formatted(CENTER_ID, SHIFT_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.centerName").value("CCET"))
                .andExpect(jsonPath("$.shifts[0].name").value("Matutino"));
    }

    @Test
    void createRequiresCenterAndAtLeastOneShift() throws Exception {
        mvc.perform(post("/courses").contentType(MediaType.APPLICATION_JSON).content("""
                        {"acronym": "ESW", "description": "Engenharia de Software", "shiftIds": []}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("centerId")))
                .andExpect(jsonPath("$.fields[*].field").value(hasItem("shiftIds")));
        verifyNoInteractions(service);
    }

    @Test
    void updateDoesNotAcceptTheCenter() throws Exception {
        // The CA of the course is fixed after registration (same reasoning as D27).
        mvc.perform(put("/courses/{id}", ID).contentType(MediaType.APPLICATION_JSON).content("""
                        {"centerId": "%s", "acronym": "ESW", "description": "Engenharia de Software",
                         "shiftIds": ["%s"]}""".formatted(CENTER_ID, SHIFT_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("centerId"));
        verifyNoInteractions(service);
    }

    @Test
    void searchFiltersByCenterAndStatus() throws Exception {
        when(service.search(CENTER_ID, RegistrationStatus.ACTIVE)).thenReturn(List.of(response()));

        mvc.perform(get("/courses").param("centerId", CENTER_ID.toString()).param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].acronym").value("ESW"));
    }

    @Test
    void getUnknownCourseReturns404() throws Exception {
        when(service.get(ID)).thenThrow(new ResourceNotFoundException("Curso não encontrado."));

        mvc.perform(get("/courses/{id}", ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Curso não encontrado."));
    }

    @Test
    void deactivateAlreadyInactiveReturns422() throws Exception {
        when(service.deactivate(ID)).thenThrow(new BusinessRuleException("O curso já está inativo."));

        mvc.perform(patch("/courses/{id}/deactivate", ID))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("O curso já está inativo."));
    }

    @Test
    void assignCoordinatorRequiresProfessor() throws Exception {
        mvc.perform(put("/courses/{id}/coordinator", ID).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0].field").value("professorId"));
        verifyNoInteractions(service);
    }

    private static CourseResponse response() {
        return new CourseResponse(ID, CENTER_ID, "CCET", "ESW", "Engenharia de Software",
                LocalDate.of(2026, 10, 9), RegistrationStatus.ACTIVE,
                List.of(new ShiftResponse(SHIFT_ID, "Matutino", RegistrationStatus.ACTIVE)), null, List.of());
    }
}
