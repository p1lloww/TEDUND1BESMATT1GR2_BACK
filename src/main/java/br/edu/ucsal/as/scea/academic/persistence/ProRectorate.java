package br.edu.ucsal.as.scea.academic.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Pro-rectorate of an IES, part of an {@link Institution} (RF006, D04, DOC-01).
 *
 * <p>Composes its pro-rector appointments: the current one has no end date (RN002).
 * Created only by {@link Institution#addProRectorate}.
 */
@Entity
@Table(name = "academic_pro_rectorate")
public class ProRectorate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private RegistrationStatus status;

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "pro_rectorate_id", nullable = false, updatable = false)
    @OrderBy("startedAt DESC")
    @BatchSize(size = 50)
    private List<ProRectorateAppointment> appointments = new ArrayList<>();

    /** For JPA only. */
    protected ProRectorate() {
    }

    ProRectorate(String name) {
        this.name = name;
        this.status = RegistrationStatus.ACTIVE;
    }

    /**
     * Checks the rules of a new appointment that depend only on this pro-rectorate: it must be
     * active (RN008) and the person must not already be the current pro-rector.
     */
    public void checkCanAppointProRector(String proRectorName) {
        if (!isActive()) {
            throw new BusinessRuleException("A pró-reitoria está inativa e não pode receber nova nomeação.");
        }
        currentAppointment()
                .filter(current -> current.getProRectorName().equalsIgnoreCase(proRectorName))
                .ifPresent(current -> {
                    throw new BusinessRuleException("name", "Esta pessoa já é o pró-reitor vigente.");
                });
    }

    /** Ends the current appointment, if any; it stays in the history (RN002). */
    public void endCurrentAppointment(LocalDate endedAt) {
        currentAppointment().ifPresent(current -> current.end(endedAt));
    }

    /** Appoints a new pro-rector; the current one, if any, is ended on the same date (RN002). */
    public ProRectorateAppointment appointProRector(String proRectorName, LocalDate startedAt) {
        checkCanAppointProRector(proRectorName);
        endCurrentAppointment(startedAt);
        ProRectorateAppointment appointment = new ProRectorateAppointment(proRectorName, startedAt);
        appointments.add(0, appointment);
        return appointment;
    }

    public Optional<ProRectorateAppointment> currentAppointment() {
        return appointments.stream().filter(ProRectorateAppointment::isCurrent).findFirst();
    }

    void rename(String name) {
        this.name = name;
    }

    /** Logical deactivation (D07). The appointment history is kept. */
    public void deactivate() {
        if (!isActive()) {
            throw new BusinessRuleException("A pró-reitoria já está inativa.");
        }
        this.status = RegistrationStatus.INACTIVE;
    }

    public boolean isActive() {
        return status == RegistrationStatus.ACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    /** Appointment history, most recent first. Read-only: use {@link #appointProRector}. */
    public List<ProRectorateAppointment> getAppointments() {
        return Collections.unmodifiableList(appointments);
    }
}
