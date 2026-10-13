package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportRequest;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSoftwareItem;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSpace;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RequestReportPdfTest {

    @Test
    void rendersSpacesRequestsStatusJustificationAndSoftwareAsAReadablePdf() throws Exception {
        UUID spaceId = UUID.randomUUID();
        RequestReportResponse report = new RequestReportResponse(RequestReportResponse.Audience.COLLABORATOR,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), UUID.randomUUID(), "Ana Souza",
                UUID.randomUUID(), "CCET", List.of(new ReportSpace(spaceId, "LAB01", "Laboratório 01",
                        SpaceType.LABORATORY, "Informática", 30, "Bloco A", LocalDate.of(2026, 1, 10),
                        "ACTIVE", "Ativo", null)),
                List.of(new ReportRequest(UUID.randomUUID(), RequestType.SOFTWARE, spaceId, "LAB01",
                        "Laboratório 01", UUID.randomUUID(), "Carlos Lima", LocalDate.of(2026, 10, 5),
                        null, null, null, "REJECTED", "Reprovada", "Licença indisponível.",
                        UUID.randomUUID(), "Ana Souza", Instant.parse("2026-10-06T12:00:00Z"),
                        List.of(new ReportSoftwareItem("MATLAB", "https://example.com/matlab",
                                LicenseType.PROPRIETARY, "Aulas de cálculo.")))));

        byte[] bytes = new RequestReportPdf().render(report);

        assertThat(bytes).startsWith("%PDF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        try (PDDocument document = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Relatório do colaborador", "Laboratório 01", "Reprovada",
                    "Licença indisponível.", "MATLAB", "Aulas de cálculo.");
        }
    }

    @Test
    void showsTypesInPortugueseInsteadOfTheEnumNames() throws Exception {
        String text = text(new RequestReportPdf().render(report("Licença indisponível.", "Carlos Lima")));

        assertThat(text).contains("Instalação de software", "Reserva de espaço", "Laboratório |", "Proprietário");
        assertThat(text).doesNotContain("SOFTWARE", "RESERVATION", "LABORATORY", "PROPRIETARY");
    }

    @Test
    void tabsLineBreaksAndOtherControlCharactersBecomeSpacesInsteadOfFailingTheReport() throws Exception {
        String text = text(new RequestReportPdf().render(
                report("Conflito\tcom a semana\r\nde provas\u0007.", "Carlos Lima")));

        assertThat(text).contains("Conflito com a semana");
        assertThat(text).contains("de provas");
    }

    @Test
    void aNameThatWasNotFoundIsShownAsADashAndNotAsNull() throws Exception {
        String text = text(new RequestReportPdf().render(report("Licença indisponível.", null)));

        assertThat(text).contains("Solicitante: -").doesNotContain("null");
    }

    private static RequestReportResponse report(String justification, String requesterName) {
        UUID spaceId = UUID.randomUUID();
        return new RequestReportResponse(RequestReportResponse.Audience.COLLABORATOR,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), UUID.randomUUID(), "Ana Souza",
                UUID.randomUUID(), "CCET", List.of(new ReportSpace(spaceId, "LAB01", "Laboratório 01",
                        SpaceType.LABORATORY, "Informática", 30, "Bloco A", LocalDate.of(2026, 1, 10),
                        "ACTIVE", "Ativo", null)),
                List.of(new ReportRequest(UUID.randomUUID(), RequestType.RESERVATION, spaceId, "LAB01",
                                "Laboratório 01", UUID.randomUUID(), requesterName, LocalDate.of(2026, 10, 4),
                                LocalDate.of(2026, 10, 9), LocalTime.of(7, 0), LocalTime.of(9, 30), "REJECTED",
                                "Reprovada", justification, UUID.randomUUID(), "Ana Souza",
                                Instant.parse("2026-10-06T12:00:00Z"), List.of()),
                        new ReportRequest(UUID.randomUUID(), RequestType.SOFTWARE, spaceId, "LAB01",
                                "Laboratório 01", UUID.randomUUID(), requesterName, LocalDate.of(2026, 10, 5),
                                null, null, null, "INSTALLED", "Instalada", null,
                                UUID.randomUUID(), "Ana Souza", Instant.parse("2026-10-06T12:00:00Z"),
                                List.of(new ReportSoftwareItem("MATLAB", "https://example.com/matlab",
                                        LicenseType.PROPRIETARY, "Aulas de cálculo.")))));
    }

    private static String text(byte[] bytes) throws Exception {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(document);
        }
    }
}
