package br.edu.ucsal.as.scea.spaces.controller;

import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import br.edu.ucsal.as.scea.spaces.service.SpaceCatalogService;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceCatalogResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * REST endpoint of the consultation of spaces by the user (ESP-06, RF038).
 *
 * <p>Only translates HTTP to the service call: the rules are in {@link SpaceCatalogService}
 * (RNF022). The user and their IES come from the logged-in account (RN030, D26), never from a
 * parameter. The route is of the Usuário profile (IDA-03); the routes of {@link SpaceController} stay
 * with the Colaborador.
 */
@RestController
@PreAuthorize(AccessProfiles.USER)
@RequestMapping("/spaces/catalog")
@Tag(name = "Consulta de espaços", description = "Espaços ativos da IES do usuário, com recursos e períodos reservados (RF038)")
public class SpaceCatalogController {

    private final SpaceCatalogService service;

    public SpaceCatalogController(SpaceCatalogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista os espaços ativos da IES do usuário, com recursos e períodos reservados",
            description = """
                    Em laboratório de informática (`computerLab: true`) vêm o tipo de computador e os softwares, \\
                    e o `id` do espaço é o `computerLabId` da solicitação de software. Os períodos reservados são \\
                    as reservas aprovadas de `from` a `to`; sem `from`, de hoje em diante.""")
    public List<SpaceCatalogResponse> list(
            @AuthenticationPrincipal Jwt token,
            @Parameter(description = "Primeira data dos períodos reservados; se ausente, hoje")
            @RequestParam(required = false) LocalDate from,
            @Parameter(description = "Última data dos períodos reservados; se ausente, sem limite")
            @RequestParam(required = false) LocalDate to) {
        return service.list(UUID.fromString(token.getSubject()), from, to);
    }
}
