package br.edu.ucsal.as.scea.academic.controller;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import br.edu.ucsal.as.scea.academic.persistence.RegistrationStatus;
import br.edu.ucsal.as.scea.academic.service.AcademicCenterService;
import br.edu.ucsal.as.scea.academic.service.dto.AcademicCenterResponse;
import br.edu.ucsal.as.scea.academic.service.dto.AssignCoordinatorRequest;
import br.edu.ucsal.as.scea.academic.service.dto.CreateAcademicCenterRequest;
import br.edu.ucsal.as.scea.academic.service.dto.UpdateAcademicCenterRequest;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST endpoints of the Academic Center and its coordinator (EST-02, RF009 to RF011).
 *
 * <p>Only translates HTTP to service calls: rules and validations are in {@link AcademicCenterService}
 * and in the entity (RNF022, D24). There is no DELETE (D07). Access restricted to the administrator
 * when authentication exists (IDA cards, RNF010).
 */
@RestController
@PreAuthorize(AccessProfiles.ADMIN)
@RequestMapping("/academic-centers")
@Tag(name = "Centro Acadêmico", description = "Centro Acadêmico (Escola) e coordenador (RF009 a RF011)")
public class AcademicCenterController {

    private final AcademicCenterService service;

    public AcademicCenterController(AcademicCenterService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista os CAs, paginada e ordenada por nome, com filtros opcionais por nome "
            + "(contém, sem diferenciar maiúsculas), IES e situação (RF020)")
    public PageResponse<AcademicCenterResponse> search(@RequestParam(required = false) @Size(max = 150) String name,
                                                       @RequestParam(required = false) UUID institutionId,
                                                       @RequestParam(required = false) RegistrationStatus status,
                                                       @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) int page,
                                                       @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE)
                                                       @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return service.search(name, institutionId, status, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha um CA com a IES, o coordenador vigente e o histórico de coordenadores")
    public AcademicCenterResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um CA (ativo, com a data de hoje) numa IES ativa")
    public AcademicCenterResponse create(@Valid @RequestBody CreateAcademicCenterRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita os dados cadastrais do CA (a IES não muda, D27)")
    public AcademicCenterResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateAcademicCenterRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Inativa o CA (não há exclusão)")
    public AcademicCenterResponse deactivate(@PathVariable UUID id) {
        return service.deactivate(id);
    }

    @PutMapping("/{id}/coordinator")
    @Operation(summary = "Define o coordenador (docente ativo do CA); o anterior vai para o histórico")
    public AcademicCenterResponse assignCoordinator(@PathVariable UUID id,
                                                    @Valid @RequestBody AssignCoordinatorRequest request) {
        return service.assignCoordinator(id, request);
    }
}
