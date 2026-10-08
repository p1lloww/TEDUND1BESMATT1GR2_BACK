package br.edu.ucsal.as.scea.academic.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Pro-rectorate of an IES (RF006, D04). The pro-rector is kept in {@link ProRectorateAppointment}.
 */
@Entity
@Table(name = "academic_pro_rectorate")
public class ProRectorate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private Status status;

    protected ProRectorate() {
        // required by JPA
    }

    public ProRectorate(UUID institutionId, String name) {
        this.institutionId = institutionId;
        this.name = name;
        this.status = Status.ACTIVE;
    }

    public void rename(String name) {
        this.name = name;
    }

    /** Logical deactivation (D07). */
    public void deactivate() {
        this.status = Status.INACTIVE;
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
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

    public Status getStatus() {
        return status;
    }
}
