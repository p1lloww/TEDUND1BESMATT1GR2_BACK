package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import br.edu.ucsal.as.scea.spaces.service.InstalledSoftwareService;
import br.edu.ucsal.as.scea.spaces.service.SpaceActor;
import br.edu.ucsal.as.scea.spaces.service.SpaceActorResolver;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints of the software installed in a computer lab, kept by the collaborator (ESP-03,
 * RF027, RN014).
 *
 * <p>Only translates HTTP to service calls: rules and validations are in
 * {@link InstalledSoftwareService} and in the entity (RNF022, D24). There is no DELETE (D07). The
 * collaborator and their CA come from the logged-in account (RN015), never from the body. Every
 * route is of the Colaborador profile (IDA-03); without a token the filter refuses with 401.
 */
@RestController
@PreAuthorize(AccessProfiles.COLLABORATOR)
@RequestMapping("/spaces/{labId}/software")
@Tag(name = "Softwares do laboratório", description = "Softwares instalados nos laboratórios de informática do CA do colaborador (RF027)")
public class InstalledSoftwareController {

    private final InstalledSoftwareService service;
    private final SpaceActorResolver actors;

    public InstalledSoftwareController(InstalledSoftwareService service, SpaceActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    @Operation(summary = "Lista os softwares do laboratório de informática, ordenados pelo nome (404 se o espaço não for um)")
    public List<InstalledSoftwareResponse> list(@PathVariable UUID labId) {
        return service.listByLab(labId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra um software (nome, URL, tipo Proprietário ou Livre, objetivo e disciplinas) "
            + "num laboratório de informática ativo do CA do colaborador")
    public InstalledSoftwareResponse register(@AuthenticationPrincipal Jwt token, @PathVariable UUID labId,
                                              @RequestBody InstalledSoftwareRequest request) {
        return service.register(actor(token), labId, request);
    }

    @PutMapping("/{softwareId}")
    @Operation(summary = "Edita os dados e as disciplinas do software (o laboratório e a data da instalação não mudam)")
    public InstalledSoftwareResponse update(@AuthenticationPrincipal Jwt token, @PathVariable UUID labId,
                                            @PathVariable UUID softwareId,
                                            @RequestBody InstalledSoftwareRequest request) {
        return service.update(actor(token), labId, softwareId, request);
    }

    /** The token subject is the account id (IDA-02); the filter already refused requests without token. */
    private SpaceActor actor(Jwt token) {
        return actors.resolve(UUID.fromString(token.getSubject()));
    }
}
