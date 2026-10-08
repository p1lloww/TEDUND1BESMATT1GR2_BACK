package br.edu.ucsal.as.scea.academic.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Appointment of a rector to an IES (RF005, RN001).
 *
 * <p>The table is the rector history: the current rector is the one without {@code endedAt}.
 * A partial unique index in the database guarantees only one current rector per IES.
 */
@Entity
@Table(name = "academic_rector")
public class Rector {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "started_at", nullable = false)
    private LocalDate startedAt;

    @Column(name = "ended_at")
    private LocalDate endedAt;

    protected Rector() {
        // required by JPA
    }

    public Rector(UUID institutionId, String name, LocalDate startedAt) {
        this.institutionId = institutionId;
        this.name = name;
        this.startedAt = startedAt;
    }

    /** Ends the appointment; the rector stays only in the history (RN001). */
    public void end(LocalDate date) {
        this.endedAt = date;
    }

    public boolean isCurrent() {
        return endedAt == null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public String getName() {
        return name;
    }

    public LocalDate getStartedAt() {
        return startedAt;
    }

    public LocalDate getEndedAt() {
        return endedAt;
    }
}
