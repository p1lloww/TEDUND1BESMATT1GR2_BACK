package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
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
 * Academic space of an Academic Center (RF025, RF028, RF029, DOC-03).
 *
 * <p>Keeps only the registration status: availability by date and time is calculated in Requests
 * (D01). The CA (RN013) and the type (RN011, D29) are fixed after registration. Following D24, the
 * rules that depend only on the space are here; the ones that need other records (active CA,
 * unique acronym in the CA, scope of the collaborator) stay in the service. There is no delete (D07).
 */
@Entity
@Table(name = "spaces_space")
public class Space {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Only the id of the CA, which belongs to the academic module (D16). */
    @Column(name = "academic_center_id", nullable = false, updatable = false)
    private UUID academicCenterId;

    @Column(name = "acronym", nullable = false, length = 20)
    private String acronym;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "space_type", nullable = false, length = 20, updatable = false)
    private SpaceType type;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "location", nullable = false, length = 150)
    private String location;

    @Column(name = "registered_at", nullable = false, updatable = false)
    private LocalDate registeredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private SpaceStatus status;

    @Column(name = "inactivation_reason", length = 300)
    private String inactivationReason;

    /** For JPA only. */
    protected Space() {
    }

    /** New space: ACTIVE ("disponível", RN012), registered on the given date, in one CA (RN013). */
    public static Space create(UUID academicCenterId, String acronym, String name, SpaceType type,
                               String description, int capacity, String location, LocalDate registeredAt) {
        if (academicCenterId == null) {
            throw new BusinessRuleException("academicCenterId", "O centro acadêmico é obrigatório.");
        }
        if (type == null) {
            throw new BusinessRuleException("type", "O tipo do espaço é obrigatório.");
        }
        Space space = new Space();
        space.academicCenterId = academicCenterId;
        space.type = type;
        space.registeredAt = registeredAt;
        space.status = SpaceStatus.ACTIVE;
        space.update(acronym, name, description, capacity, location);
        return space;
    }

    /** Changes the registration data (RF028). The CA and the type do not change (RN013, D29). */
    public void update(String acronym, String name, String description, int capacity, String location) {
        String newAcronym = required(acronym, "acronym", "A sigla é obrigatória.", 20);
        String newName = required(name, "name", "O nome é obrigatório.", 150);
        String newLocation = required(location, "location", "A localização é obrigatória.", 150);
        if (capacity <= 0) {
            throw new BusinessRuleException("capacity", "A capacidade deve ser maior que zero.");
        }
        String newDescription = (description == null || description.isBlank()) ? null : description.strip();
        if (newDescription != null && newDescription.length() > 500) {
            throw new BusinessRuleException("description", "A descrição deve ter no máximo 500 caracteres.");
        }
        this.acronym = newAcronym;
        this.name = newName;
        this.location = newLocation;
        this.capacity = capacity;
        this.description = newDescription;
    }

    /** Logical deactivation with the reason that prevents its use (RF029, RN007, D07). */
    public void deactivate(String reason) {
        this.inactivationReason = checkCanDeactivate(reason);
        this.status = SpaceStatus.INACTIVE;
    }

    /**
     * Checks, without changing anything, that the space can be deactivated with the reason: the
     * request that still waits for the confirmation (ESP-05, D10) is refused for the same causes.
     *
     * @return the reason as it would be stored
     */
    public String checkCanDeactivate(String reason) {
        if (!isActive()) {
            throw new BusinessRuleException("O espaço já está inativo.");
        }
        return required(reason, "reason", "Informe o motivo da inativação.", 300);
    }

    public boolean isActive() {
        return status == SpaceStatus.ACTIVE;
    }

    private static String required(String value, String field, String message, int max) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field, message);
        }
        String stripped = value.strip();
        if (stripped.length() > max) {
            throw new BusinessRuleException(field, "Use no máximo " + max + " caracteres.");
        }
        return stripped;
    }

    // ---------------------------------------------------------------- getters

    public UUID getId() {
        return id;
    }

    public UUID getAcademicCenterId() {
        return academicCenterId;
    }

    public String getAcronym() {
        return acronym;
    }

    public String getName() {
        return name;
    }

    public SpaceType getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getLocation() {
        return location;
    }

    public LocalDate getRegisteredAt() {
        return registeredAt;
    }

    public SpaceStatus getStatus() {
        return status;
    }

    public String getInactivationReason() {
        return inactivationReason;
    }
}
