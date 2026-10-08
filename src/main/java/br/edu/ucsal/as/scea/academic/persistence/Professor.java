package br.edu.ucsal.as.scea.academic.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Professor of an Academic Center (RF015, RN006, DOC-01).
 *
 * <p><strong>Minimal version, created by EST-02</strong> only so the coordinator of a CA can be
 * appointed (RN004, D19): it maps the existing table and has no registration rules yet.
 * Registration, editing, deactivation with reason (RN009) and the account creation (D15, D25)
 * belong to EST-04, which completes this class.
 *
 * <p>{@code @BatchSize}: the coordinators of a list of CAs load their professors in batches, not
 * one query per professor.
 */
@Entity
@Table(name = "academic_professor")
@BatchSize(size = 50)
public class Professor {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "registration_number", nullable = false, length = 30)
    private String registrationNumber;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    /** Every professor belongs to exactly one CA (RN006). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "center_id", nullable = false)
    private AcademicCenter center;

    @Column(name = "registered_at", nullable = false)
    private LocalDate registeredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private RegistrationStatus status;

    /** For JPA only. */
    protected Professor() {
    }

    /** New active professor (RF015). The rules of the registration are in EST-04. */
    public Professor(String registrationNumber, String fullName, String email, String phone,
                     AcademicCenter center, LocalDate registeredAt) {
        this.registrationNumber = registrationNumber;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.center = center;
        this.registeredAt = registeredAt;
        this.status = RegistrationStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == RegistrationStatus.ACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public AcademicCenter getCenter() {
        return center;
    }

    public LocalDate getRegisteredAt() {
        return registeredAt;
    }

    public RegistrationStatus getStatus() {
        return status;
    }
}
