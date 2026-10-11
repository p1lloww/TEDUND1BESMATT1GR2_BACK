package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Objects;
import java.util.UUID;

/**
 * Data of the computer lab (RF026, RN014). It shares the id of its space ({@code space_id}).
 * Only a LABORATORY space can have this row: the database guarantees it with the composite FK
 * (space_id, space_type) and the rule is also checked here. The column space_type keeps the
 * database DEFAULT 'LABORATORY'.
 */
@Entity
@Table(name = "spaces_computer_lab")
public class ComputerLab {

    @Id
    @Column(name = "space_id", nullable = false, updatable = false)
    private UUID spaceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "computer_type_id", nullable = false)
    private ComputerType computerType;

    protected ComputerLab() {
    }

    /** Marks an active LABORATORY space as a computer lab. */
    public static ComputerLab mark(Space space, ComputerType computerType) {
        requireSpaceAcceptsComputerLab(space);
        ComputerLab lab = new ComputerLab();
        lab.spaceId = Objects.requireNonNull(space.getId(), "space.id");
        lab.computerType = requireActiveType(computerType);
        return lab;
    }

    public void changeComputerType(Space space, ComputerType computerType) {
        requireSpaceAcceptsComputerLab(space);
        this.computerType = requireActiveType(computerType);
    }

    private static void requireSpaceAcceptsComputerLab(Space space) {
        if (space.getType() != SpaceType.LABORATORY) {
            throw new BusinessRuleException("type",
                    "Só espaço do tipo laboratório pode ser laboratório de informática.");
        }
        if (!space.isActive()) {
            throw new BusinessRuleException("status",
                    "O espaço está inativo e não recebe novos vínculos.");
        }
    }

    private static ComputerType requireActiveType(ComputerType computerType) {
        if (computerType == null) {
            throw new BusinessRuleException("computerTypeId",
                    "O tipo de computador é obrigatório para laboratório de informática.");
        }
        if (!computerType.isActive()) {
            throw new BusinessRuleException("computerTypeId",
                    "O tipo de computador está inativo e não pode receber novos vínculos.");
        }
        return computerType;
    }

    public UUID getSpaceId() {
        return spaceId;
    }

    public ComputerType getComputerType() {
        return computerType;
    }
}
