package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import br.edu.ucsal.as.scea.spaces.service.SpaceActor;
import br.edu.ucsal.as.scea.spaces.service.SpaceActorResolver;
import br.edu.ucsal.as.scea.spaces.service.SpaceService;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerLabResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.DeactivateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.DeactivationResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SetComputerTypeRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.UpdateSpaceRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints of the academic space, kept by the collaborator (ESP-01, RF025, RF028, RF029), and
 * of its computer lab data (ESP-02, RF026).
 *
 * <p>Only translates HTTP to service calls: rules and validations are in {@link SpaceService} and
 * in the entity (RNF022, D24). There is no DELETE (D07). The changes need the token: the
 * collaborator and their CA come from the logged-in account (RN015), never from the body. Every
 * route is of the Colaborador profile (IDA-03); without a token the filter refuses with 401.
 */
@RestController
@PreAuthorize(AccessProfiles.COLLABORATOR)
@RequestMapping("/spaces")
@Tag(name = "Espaço acadêmico", description = "Espaços acadêmicos do CA do colaborador (RF025, RF028, RF029)")
public class SpaceController {

    private final SpaceService service;
    private final SpaceActorResolver actors;

    public SpaceController(SpaceService service, SpaceActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    @Operation(summary = "Lista os espaços de um CA, ordenados pela sigla (sem o CA, os do CA do colaborador)")
    public List<SpaceResponse> listByCenter(
            @AuthenticationPrincipal Jwt token,
            @Parameter(description = "CA dos espaços; se ausente, o CA do colaborador")
            @RequestParam(required = false) UUID centerId) {
        return service.listByCenter(actor(token), centerId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha um espaço")
    public SpaceResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um espaço (disponível, com a data de hoje) no CA do colaborador, que deve estar ativo")
    public SpaceResponse create(@AuthenticationPrincipal Jwt token, @Valid @RequestBody CreateSpaceRequest request) {
        return service.create(actor(token), request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita sigla, nome, descrição, capacidade e localização (o CA e o tipo não mudam)")
    public SpaceResponse update(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                @Valid @RequestBody UpdateSpaceRequest request) {
        return service.update(actor(token), id, request);
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Inativa o espaço informando o motivo (não há exclusão)", description = """
            Sem `confirmed: true` nada é alterado: a resposta traz `deactivated: false` e as reservas \
            aprovadas de hoje em diante que serão afetadas. Com `confirmed: true` o espaço é inativado; \
            as reservas continuam aprovadas (D10, D38).""")
    public DeactivationResponse deactivate(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                    @Valid @RequestBody DeactivateSpaceRequest request) {
        return service.deactivate(actor(token), id, request.reason(), Boolean.TRUE.equals(request.confirmed()));
    }

    @PutMapping("/{id}/computer-lab")
    @Operation(summary = "Marca o laboratório como de informática ou troca o tipo de computador (só espaço do tipo laboratório)")
    public ComputerLabResponse setComputerType(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                               @Valid @RequestBody SetComputerTypeRequest request) {
        return service.setComputerType(actor(token), id, request.computerTypeId());
    }

    @GetMapping("/{id}/computer-lab")
    @Operation(summary = "Mostra o tipo de computador do laboratório de informática (404 se o espaço não for um)")
    public ComputerLabResponse computerLab(@PathVariable UUID id) {
        return service.computerLab(id);
    }

    /** The token subject is the account id (IDA-02); the filter already refused requests without token. */
    private SpaceActor actor(Jwt token) {
        return actors.resolve(UUID.fromString(token.getSubject()));
    }
}
