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

import java.util.UUID;

/** Computer type: item of the configurable list of the computer labs (D04, RF026). */
@Entity
@Table(name = "spaces_computer_type")
public class ComputerType {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SpaceStatus status;

    protected ComputerType() {
    }

    public static ComputerType create(String name) {
        ComputerType type = new ComputerType();
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("name", "O nome do tipo de computador é obrigatório.");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 100) {
            throw new BusinessRuleException("name", "Máximo de 100 caracteres.");
        }
        type.name = trimmed;
        type.status = SpaceStatus.ACTIVE;
        return type;
    }

    /** Nothing is deleted (D07): an inactive type no longer receives new links (RN008). */
    public void deactivate() {
        if (status == SpaceStatus.INACTIVE) {
            throw new BusinessRuleException("status", "O tipo de computador já está inativo.");
        }
        this.status = SpaceStatus.INACTIVE;
    }

    public boolean isActive() {
        return status == SpaceStatus.ACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public SpaceStatus getStatus() {
        return status;
    }
}
