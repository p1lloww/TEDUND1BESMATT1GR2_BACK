package br.edu.ucsal.as.scea.spaces.persistence;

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

@Entity
@Table(name = "spaces_space")
public class Space {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "academic_center_id", nullable = false, updatable = false)
    private UUID academicCenterId;

    @Column(nullable = false, length = 20)
    private String acronym;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "space_type", nullable = false, length = 20)
    private SpaceType type;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false, length = 150)
    private String location;

    @Column(name = "registered_at", nullable = false, updatable = false)
    private LocalDate registeredAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SpaceStatus status;

    @Column(name = "inactivation_reason", length = 300)
    private String inactivationReason;

    protected Space() {
    }

    /** RN012: o espaço nasce ACTIVE (disponível). */
    public static Space create(UUID academicCenterId, String acronym, String name, SpaceType type,
                               String description, int capacity, String location,
                               LocalDate registeredAt) {
        Space space = new Space();
        if (academicCenterId == null) {
            throw new BusinessRuleException("academicCenterId", "O centro acadêmico é obrigatório.");
        }
        space.academicCenterId = academicCenterId;
        space.registeredAt = registeredAt;
        space.status = SpaceStatus.ACTIVE;
        space.fill(acronym, name, type, description, capacity, location);
        return space;
    }

    /** O centro acadêmico não muda na edição. */
    public void update(String acronym, String name, SpaceType type, String description,
                       int capacity, String location) {
        fill(acronym, name, type, description, capacity, location);
    }

    /** RF029 e RN007: não se exclui, só se inativa, com motivo. */
    public void deactivate(String reason) {
        if (status == SpaceStatus.INACTIVE) {
            throw new BusinessRuleException("status", "O espaço já está inativo.");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("reason", "Informe o motivo da inativação.");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 300) {
            throw new BusinessRuleException("reason", "O motivo deve ter no máximo 300 caracteres.");
        }
        this.status = SpaceStatus.INACTIVE;
        this.inactivationReason = trimmed;
    }

    public boolean isActive() {
        return status == SpaceStatus.ACTIVE;
    }

    private void fill(String acronym, String name, SpaceType type, String description,
                      int capacity, String location) {
        this.acronym = required(acronym, "acronym", "A sigla é obrigatória.", 20);
        this.name = required(name, "name", "O nome é obrigatório.", 150);
        this.location = required(location, "location", "A localização é obrigatória.", 150);
        if (type == null) {                                   // RN011
            throw new BusinessRuleException("type", "O tipo do espaço é obrigatório.");
        }
        if (capacity <= 0) {
            throw new BusinessRuleException("capacity", "A capacidade deve ser maior que zero.");
        }
        if (description != null && description.length() > 500) {
            throw new BusinessRuleException("description",
                    "A descrição deve ter no máximo 500 caracteres.");
        }
        this.type = type;
        this.capacity = capacity;
        this.description = (description == null || description.isBlank()) ? null : description.trim();
    }

    private static String required(String value, String field, String message, int max) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field, message);
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessRuleException(field, "Máximo de " + max + " caracteres.");
        }
        return trimmed;
    }

    public UUID getId() { return id; }
    public UUID getAcademicCenterId() { return academicCenterId; }
    public String getAcronym() { return acronym; }
    public String getName() { return name; }
    public SpaceType getType() { return type; }
    public String getDescription() { return description; }
    public int getCapacity() { return capacity; }
    public String getLocation() { return location; }
    public LocalDate getRegisteredAt() { return registeredAt; }
    public SpaceStatus getStatus() { return status; }
    public String getInactivationReason() { return inactivationReason; }
}
