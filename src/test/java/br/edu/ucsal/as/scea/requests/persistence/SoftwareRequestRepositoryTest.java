package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** JPA mapping of a software request and its items against PostgreSQL (SOL-09). */
@SpringBootTest
@Transactional
class SoftwareRequestRepositoryTest {

    @Autowired
    private SoftwareRequestRepository requests;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void savesThePendingRequestAndItsSoftwareItems() {
        UUID lab = UUID.randomUUID();
        UUID professor = UUID.randomUUID();
        UUID center = UUID.randomUUID();
        SoftwareRequest request = SoftwareRequest.create(lab, professor, center,
                LocalDate.of(2026, 10, 12), List.of(
                        item("VS Code", LicenseType.FREE),
                        item("IntelliJ IDEA", LicenseType.PROPRIETARY)));

        SoftwareRequest saved = requests.saveAndFlush(request);

        assertThat(saved.getId()).isNotNull();
        assertThat(jdbc.queryForMap("""
                SELECT computer_lab_id, requester_professor_id, requester_center_id, request_date, status
                  FROM requests_software_request WHERE id = ?""", saved.getId()))
                .containsEntry("computer_lab_id", lab)
                .containsEntry("requester_professor_id", professor)
                .containsEntry("requester_center_id", center)
                .containsEntry("request_date", java.sql.Date.valueOf("2026-10-12"))
                .containsEntry("status", "PENDING");
        assertThat(jdbc.queryForList("""
                SELECT software_name, license_type
                  FROM requests_software_request_item
                 WHERE software_request_id = ? ORDER BY software_name""", saved.getId()))
                .hasSize(2)
                .anySatisfy(row -> assertThat(row)
                        .containsEntry("software_name", "VS Code")
                        .containsEntry("license_type", "FREE"));
    }

    @Test
    void editingReplacesThePersistedItems() {
        UUID author = UUID.randomUUID();
        SoftwareRequest request = requests.saveAndFlush(SoftwareRequest.create(UUID.randomUUID(),
                author, UUID.randomUUID(), LocalDate.of(2026, 10, 12),
                List.of(item("VS Code", LicenseType.FREE))));

        request.update(author, UUID.randomUUID(), List.of(item("PostgreSQL", LicenseType.FREE)));
        requests.saveAndFlush(request);

        assertThat(jdbc.queryForList("""
                SELECT software_name FROM requests_software_request_item
                 WHERE software_request_id = ?""", String.class, request.getId()))
                .containsExactly("PostgreSQL");
    }

    @Test
    void findsOnlyPendingRequestsOfTheGivenLaboratories() {
        UUID firstLab = UUID.randomUUID();
        UUID secondLab = UUID.randomUUID();
        UUID outsideLab = UUID.randomUUID();
        UUID author = UUID.randomUUID();
        UUID center = UUID.randomUUID();
        SoftwareRequest first = requests.saveAndFlush(SoftwareRequest.create(firstLab, author, center,
                LocalDate.of(2026, 10, 10), List.of(item("VS Code", LicenseType.FREE))));
        SoftwareRequest approved = SoftwareRequest.create(secondLab, author, center,
                LocalDate.of(2026, 10, 11), List.of(item("IntelliJ", LicenseType.PROPRIETARY)));
        approved.approve(UUID.randomUUID(), java.time.Instant.parse("2026-10-12T10:00:00Z"));
        requests.saveAndFlush(approved);
        requests.saveAndFlush(SoftwareRequest.create(outsideLab, author, center,
                LocalDate.of(2026, 10, 9), List.of(item("PostgreSQL", LicenseType.FREE))));

        var page = requests.findByStatusAndComputerLabIdIn(SoftwareRequestStatus.PENDING,
                List.of(firstLab, secondLab), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(SoftwareRequest::getId).containsExactly(first.getId());
    }

    private static SoftwareRequestItem item(String name, LicenseType licenseType) {
        return SoftwareRequestItem.create(name, "https://example.com/download", licenseType,
                "Aulas de programação");
    }
}
