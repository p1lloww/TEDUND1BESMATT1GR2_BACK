package br.edu.ucsal.as.scea.requests.controller;

import br.edu.ucsal.as.scea.requests.service.RequestReportPdf;
import br.edu.ucsal.as.scea.requests.service.RequestReportService;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.shared.security.AccessProfiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** Reports of the collaborator and user, on screen and as PDF (RF037, RF047, RNF006). */
@RestController
@RequestMapping("/request-reports")
@Tag(name = "Relatórios de solicitações", description = "Relatórios por período do colaborador e do usuário")
public class RequestReportController {

    private final RequestReportService service;
    private final RequestReportPdf pdf;

    public RequestReportController(RequestReportService service, RequestReportPdf pdf) {
        this.service = service;
        this.pdf = pdf;
    }

    @GetMapping("/collaborator")
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Exibe os espaços do CA e suas solicitações aprovadas ou reprovadas no período")
    public RequestReportResponse collaborator(@AuthenticationPrincipal Jwt token,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                               LocalDate from,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                               LocalDate to) {
        return service.collaboratorReport(accountId(token), from, to);
    }

    @GetMapping(value = "/collaborator.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize(AccessProfiles.COLLABORATOR)
    @Operation(summary = "Exporta em PDF o relatório do colaborador")
    public ResponseEntity<byte[]> collaboratorPdf(@AuthenticationPrincipal Jwt token,
                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                   LocalDate from,
                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                   LocalDate to) {
        return pdf("relatorio-colaborador-" + from + "-a-" + to + ".pdf",
                service.collaboratorReport(accountId(token), from, to));
    }

    @GetMapping("/user")
    @PreAuthorize(AccessProfiles.USER)
    @Operation(summary = "Exibe as solicitações do usuário logado, com status e justificativas, no período")
    public RequestReportResponse user(@AuthenticationPrincipal Jwt token,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.userReport(accountId(token), from, to);
    }

    @GetMapping(value = "/user.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize(AccessProfiles.USER)
    @Operation(summary = "Exporta em PDF o relatório do usuário")
    public ResponseEntity<byte[]> userPdf(@AuthenticationPrincipal Jwt token,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return pdf("relatorio-usuario-" + from + "-a-" + to + ".pdf",
                service.userReport(accountId(token), from, to));
    }

    private ResponseEntity<byte[]> pdf(String filename, RequestReportResponse report) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(pdf.render(report));
    }

    private static UUID accountId(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
