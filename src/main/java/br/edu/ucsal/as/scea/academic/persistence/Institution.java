package br.edu.ucsal.as.scea.academic.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Higher education institution, IES (RF004 to RF008).
 *
 * <p>The rector and the pro-rectorates are separate tables referenced by {@code institution_id}
 * ({@link Rector}, {@link ProRectorate}). There is no delete: the IES is deactivated (D07, RN007).
 */
@Entity
@Table(name = "academic_institution")
public class Institution {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "acronym", nullable = false, length = 20)
    private String acronym;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "central_email", nullable = false, length = 254)
    private String centralEmail;

    @Column(name = "central_phone", nullable = false, length = 20)
    private String centralPhone;

    @Column(name = "registered_at", nullable = false)
    private LocalDate registeredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private Status status;

    protected Institution() {
        // required by JPA
    }

    /** New IES: active and registered on the given date (RF004). */
    public Institution(String acronym, String name, String centralEmail, String centralPhone, LocalDate registeredAt) {
        update(acronym, name, centralEmail, centralPhone);
        this.registeredAt = registeredAt;
        this.status = Status.ACTIVE;
    }

    /** Changes the registration data (RF007). Registration date and status are not edited here. */
    public void update(String acronym, String name, String centralEmail, String centralPhone) {
        this.acronym = acronym;
        this.name = name;
        this.centralEmail = centralEmail;
        this.centralPhone = centralPhone;
    }

    /** Logical deactivation (RF008, D07). */
    public void deactivate() {
        this.status = Status.INACTIVE;
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public String getAcronym() {
        return acronym;
    }

    public String getName() {
        return name;
    }

    public String getCentralEmail() {
        return centralEmail;
    }

    public String getCentralPhone() {
        return centralPhone;
    }

    public LocalDate getRegisteredAt() {
        return registeredAt;
    }

    public Status getStatus() {
        return status;
    }
}
