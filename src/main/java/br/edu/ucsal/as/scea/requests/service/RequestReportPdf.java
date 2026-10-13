package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportRequest;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSoftwareItem;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSpace;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Small, deterministic PDF rendering of request reports (RNF006, D08). */
@Component
public class RequestReportPdf {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public byte[] render(RequestReportResponse report) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Writer writer = new Writer(document);
            writer.line(report.audience() == RequestReportResponse.Audience.COLLABORATOR
                    ? "Relatório do colaborador" : "Relatório do usuário", 16, true);
            writer.line("Período: " + DATE.format(report.from()) + " a " + DATE.format(report.to()), 10, false);
            writer.line("Responsável: " + report.professorName(), 10, false);
            writer.line("Centro Acadêmico: " + report.academicCenterName(), 10, false);

            if (!report.spaces().isEmpty()) {
                writer.gap();
                writer.line("Espaços acadêmicos", 12, true);
                for (ReportSpace space : report.spaces()) {
                    writer.line(space.acronym() + " - " + space.name() + " | " + space.type()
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
                writer.line(request.type() + " | " + DATE.format(request.requestDate()) + " | "
                        + request.spaceAcronym() + " - " + request.spaceName() + " | "
                        + request.statusLabel(), 9, true);
                writer.line("Solicitante: " + request.requesterName()
                        + optional(" | Revisor: ", request.reviewerName()), 9, false);
                if (request.usageDate() != null) {
                    writer.line("Uso: " + DATE.format(request.usageDate()) + " " + request.startTime()
                            + " às " + request.endTime(), 9, false);
                }
                if (request.justification() != null) {
                    writer.line("Justificativa: " + request.justification(), 9, false);
                }
                for (ReportSoftwareItem item : request.softwareItems()) {
                    writer.line("Software: " + item.softwareName() + " | " + item.licenseType()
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

    private static final class Writer implements AutoCloseable {

        private static final float MARGIN = 48;
        private static final float BOTTOM = 48;
        private static final int MAX_CHARS = 96;
        private static final Charset WIN_1252 = Charset.forName("windows-1252");
        private static final PDType1Font REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private static final PDType1Font BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

        private final PDDocument document;
        private PDPageContentStream content;
        private float y;

        private Writer(PDDocument document) throws IOException {
            this.document = document;
            newPage();
        }

        private void line(String text, float size, boolean bold) throws IOException {
            for (String part : wrap(safe(text), MAX_CHARS)) {
                ensureRoom(size + 5);
                content.beginText();
                content.setFont(bold ? BOLD : REGULAR, size);
                content.newLineAtOffset(MARGIN, y);
                content.showText(part);
                content.endText();
                y -= size + 5;
            }
        }

        private void gap() throws IOException {
            ensureRoom(10);
            y -= 8;
        }

        private void ensureRoom(float needed) throws IOException {
            if (y - needed < BOTTOM) {
                content.close();
                newPage();
            }
        }

        private void newPage() throws IOException {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            content = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - MARGIN;
        }

        @Override
        public void close() throws IOException {
            content.close();
        }

        private static String safe(String text) {
            if (text == null) {
                return "";
            }
            StringBuilder result = new StringBuilder();
            text.replace('\n', ' ').replace('\r', ' ').codePoints().forEach(codePoint -> {
                String character = new String(Character.toChars(codePoint));
                result.append(WIN_1252.newEncoder().canEncode(character) ? character : "?");
            });
            return result.toString();
        }

        private static List<String> wrap(String text, int limit) {
            List<String> lines = new ArrayList<>();
            String remaining = text.strip();
            while (remaining.length() > limit) {
                int split = remaining.lastIndexOf(' ', limit);
                if (split <= 0) {
                    split = limit;
                }
                lines.add(remaining.substring(0, split));
                remaining = remaining.substring(split).strip();
            }
            lines.add(remaining);
            return lines;
        }
    }
}
