package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportRequest;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSoftwareItem;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSpace;
import br.edu.ucsal.as.scea.shared.pdf.PdfTextWriter;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

/** Small, deterministic PDF rendering of request reports (RNF006, D08). */
@Component
public class RequestReportPdf {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Shown in place of a name that could not be found, instead of the text "null". */
    private static final String MISSING = "-";

    public byte[] render(RequestReportResponse report) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PdfTextWriter writer = new PdfTextWriter(document);
            writer.line(report.audience() == RequestReportResponse.Audience.COLLABORATOR
                    ? "Relatório do colaborador" : "Relatório do usuário", 16, true);
            writer.line("Período: " + DATE.format(report.from()) + " a " + DATE.format(report.to()), 10, false);
            writer.line("Responsável: " + report.professorName(), 10, false);
            writer.line("Centro Acadêmico: " + report.academicCenterName(), 10, false);

            if (!report.spaces().isEmpty()) {
                writer.gap();
                writer.line("Espaços acadêmicos", 12, true);
                for (ReportSpace space : report.spaces()) {
                    writer.line(space.acronym() + " - " + space.name() + " | " + label(space.type())
                            + " | capacidade " + space.capacity() + " | " + space.statusLabel(), 9, true);
                    writer.line("Localização: " + space.location() + optional(" | Descrição: ", space.description()),
                            9, false);
                    writer.line("Cadastrado em " + DATE.format(space.registeredAt())
                            + optional(" | Motivo da inativação: ", space.inactivationReason()), 9, false);
                }
            }

            writer.gap();
            writer.line("Solicitações", 12, true);
            if (report.requests().isEmpty()) {
                writer.line("Nenhuma solicitação no período.", 9, false);
            }
            for (ReportRequest request : report.requests()) {
                writer.line(label(request.type()) + " | " + DATE.format(request.requestDate()) + " | "
                        + present(request.spaceAcronym()) + " - " + present(request.spaceName()) + " | "
                        + request.statusLabel(), 9, true);
                writer.line("Solicitante: " + present(request.requesterName())
                        + optional(" | Revisor: ", request.reviewerName()), 9, false);
                if (request.usageDate() != null) {
                    writer.line("Uso: " + DATE.format(request.usageDate()) + " " + request.startTime()
                            + " às " + request.endTime(), 9, false);
                }
                if (request.justification() != null) {
                    writer.line("Justificativa: " + request.justification(), 9, false);
                }
                for (ReportSoftwareItem item : request.softwareItems()) {
                    writer.line("Software: " + item.softwareName() + " | " + label(item.licenseType())
                            + " | " + item.downloadUrl(), 9, false);
                    writer.line("Objetivo: " + item.purpose(), 9, false);
                }
            }
            writer.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível gerar o relatório em PDF.", exception);
        }
    }

    private static String optional(String prefix, String value) {
        return value == null || value.isBlank() ? "" : prefix + value;
    }

    private static String present(String value) {
        return value == null || value.isBlank() ? MISSING : value;
    }

    /** Names shown to the user are in Portuguese (RNF003); the enum constants are English (D20). */
    private static String label(RequestType type) {
        return switch (type) {
            case RESERVATION -> "Reserva de espaço";
            case SOFTWARE -> "Instalação de software";
        };
    }

    private static String label(SpaceType type) {
        return switch (type) {
            case LABORATORY -> "Laboratório";
            case ROOM -> "Sala";
            case AUDITORIUM -> "Auditório";
        };
    }

    private static String label(LicenseType type) {
        return switch (type) {
            case PROPRIETARY -> "Proprietário";
            case FREE -> "Software Livre";
        };
    }
}
