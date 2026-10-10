package br.edu.ucsal.as.scea.shared.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sending end to end through the Mailpit of docker-compose (GES-10, D25): real Spring Mail configuration
 * from {@code application.yaml}, real SMTP, and the message read back from Mailpit's API.
 * Needs {@code docker compose up -d mailpit}, as the other integration tests need the database.
 */
@SpringBootTest
class SmtpEmailSenderIntegrationTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    private EmailSender emailSender;

    @Value("${MAILPIT_UI_PORT:8025}")
    private int mailpitUiPort;

    @Test
    void deliversTheMessageToMailpitWithAccentsIntact() throws Exception {
        String subject = "Convite para o SCEA " + UUID.randomUUID();
        String body = "Olá, João. Você foi cadastrado no SCEA; defina sua senha pelo link abaixo.";

        assertTrue(emailSender.send(new EmailMessage("joao.integracao@ucsal.br", subject, body)));

        JsonNode found = mailpit("/api/v1/search?query="
                + URLEncoder.encode("subject:\"" + subject + "\"", StandardCharsets.UTF_8));
        assertEquals(1, found.get("messages_count").asInt());
        JsonNode summary = found.get("messages").get(0);
        assertEquals("joao.integracao@ucsal.br", summary.get("To").get(0).get("Address").asString());
        assertEquals("nao-responda@scea.local", summary.get("From").get("Address").asString());

        JsonNode message = mailpit("/api/v1/message/" + summary.get("ID").asString());
        assertEquals(subject, message.get("Subject").asString());
        assertEquals(body, message.get("Text").asString().strip());
    }

    @Test
    void unreachableSmtpServerReturnsFalseWithoutThrowing() {
        JavaMailSenderImpl offline = new JavaMailSenderImpl();
        offline.setHost("127.0.0.1");
        offline.setPort(1); // nothing listens here: connection refused
        SmtpEmailSender sender = new SmtpEmailSender(offline, "SCEA <nao-responda@scea.local>");

        assertFalse(sender.send(new EmailMessage("joao@ucsal.br", "Convite para o SCEA", "Corpo")));
    }

    private JsonNode mailpit(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + mailpitUiPort + path)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        return json.readTree(response.body());
    }
}
