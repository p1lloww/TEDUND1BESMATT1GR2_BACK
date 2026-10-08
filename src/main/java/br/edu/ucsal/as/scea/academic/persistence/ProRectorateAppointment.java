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
 * Appointment of a pro-rector to a pro-rectorate (RF006, RN002).
 *
 * <p>Same history rule as {@link Rector}: the current one has no {@code endedAt}, guaranteed by a
 * partial unique index.
 */
@Entity
@Table(name = "academic_pro_rectorate_appointment")
public class ProRectorateAppointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "pro_rectorate_id", nullable = false)
    private UUID proRectorateId;

    @Column(name = "pro_rector_name", nullable = false, length = 150)
    private String proRectorName;

    @Column(name = "started_at", nullable = false)
    private LocalDate startedAt;

    @Column(name = "ended_at")
    private LocalDate endedAt;

    protected ProRectorateAppointment() {
        // required by JPA
    }

    public ProRectorateAppointment(UUID proRectorateId, String proRectorName, LocalDate startedAt) {
        this.proRectorateId = proRectorateId;
        this.proRectorName = proRectorName;
        this.startedAt = startedAt;
    }

    /** Ends the appointment; it stays only in the history (RN002). */
    public void end(LocalDate date) {
        this.endedAt = date;
    }

    public boolean isCurrent() {
        return endedAt == null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getProRectorateId() {
        return proRectorateId;
    }

    public String getProRectorName() {
        return proRectorName;
    }

    public LocalDate getStartedAt() {
        return startedAt;
    }

    public LocalDate getEndedAt() {
        return endedAt;
    }
}
