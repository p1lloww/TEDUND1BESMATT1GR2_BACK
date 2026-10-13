package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Rules that the space keeps by itself (D24): no database and no Spring, only the entity.
 */
class SpaceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 9);
    private static final UUID CENTER = UUID.randomUUID();

    private final Space lab = Space.create(CENTER, "LAB-01", "Laboratório 1", SpaceType.LABORATORY,
            null, 30, "Bloco A", TODAY);

    // ---------------------------------------------------------------- create and update

    @Test
    void newSpaceIsActiveInItsCenter() {
        // RN012: "disponível" on registration.
        assertThat(lab.getStatus()).isEqualTo(SpaceStatus.ACTIVE);
        assertThat(lab.isActive()).isTrue();
        assertThat(lab.getAcademicCenterId()).isEqualTo(CENTER);
        assertThat(lab.getRegisteredAt()).isEqualTo(TODAY);
    }

    @Test
    void typeIsRequired() {
        // RN011
        assertThatThrownBy(() -> Space.create(CENTER, "S1", "Sala 1", null, null, 10, "Bloco B", TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O tipo do espaço é obrigatório.");
    }

    @Test
    void centerIsRequired() {
        // RN013
        assertThatThrownBy(() -> Space.create(null, "S1", "Sala 1", SpaceType.ROOM, null, 10, "Bloco B", TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O centro acadêmico é obrigatório.");
    }

    @Test
    void capacityMustBePositive() {
        assertThatThrownBy(() -> Space.create(CENTER, "S1", "Sala 1", SpaceType.ROOM, null, 0, "Bloco B", TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A capacidade deve ser maior que zero.");
    }

    @Test
    void textsAreStrippedAndBlankDescriptionIsEmpty() {
        Space room = Space.create(CENTER, "  S1 ", " Sala 1 ", SpaceType.ROOM, "   ", 10, " Bloco B ", TODAY);

        assertThat(room.getAcronym()).isEqualTo("S1");
        assertThat(room.getName()).isEqualTo("Sala 1");
        assertThat(room.getLocation()).isEqualTo("Bloco B");
        assertThat(room.getDescription()).isNull();
    }

    @Test
    void updateKeepsCenterTypeAndStatus() {
        // RN013 and D29: the CA and the type are fixed after registration.
        lab.update("LAB-02", "Laboratório 2", "Com projetor", 25, "Bloco C");

        assertThat(lab.getAcronym()).isEqualTo("LAB-02");
        assertThat(lab.getCapacity()).isEqualTo(25);
        assertThat(lab.getAcademicCenterId()).isEqualTo(CENTER);
        assertThat(lab.getType()).isEqualTo(SpaceType.LABORATORY);
        assertThat(lab.isActive()).isTrue();
    }

    @Test
    void invalidUpdateChangesNothing() {
        assertThatThrownBy(() -> lab.update("LAB-02", "Laboratório 2", null, -1, "Bloco C"))
                .isInstanceOf(BusinessRuleException.class);

        assertThat(lab.getAcronym()).isEqualTo("LAB-01");
    }

    // ---------------------------------------------------------------- deactivate (RF029)

    @Test
    void deactivateRequiresReason() {
        assertThatThrownBy(() -> lab.deactivate("  "))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Informe o motivo da inativação.");
        assertThatThrownBy(() -> lab.deactivate(null))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(lab.isActive()).isTrue();
    }

    @Test
    void deactivateStoresTheReason() {
        lab.deactivate(" Manutenção ");

        assertThat(lab.getStatus()).isEqualTo(SpaceStatus.INACTIVE);
        assertThat(lab.getInactivationReason()).isEqualTo("Manutenção");
    }

    @Test
    void reasonHasAtMost300Characters() {
        assertThatThrownBy(() -> lab.deactivate("x".repeat(301)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Use no máximo 300 caracteres.");
        assertThat(lab.isActive()).isTrue();
    }

    @Test
    void checkCanDeactivateRefusesLikeDeactivateAndChangesNothing() {
        // ESP-05, D10: the request without confirmation is checked the same way.
        assertThat(lab.checkCanDeactivate(" Manutenção ")).isEqualTo("Manutenção");
        assertThatThrownBy(() -> lab.checkCanDeactivate(" "))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Informe o motivo da inativação.");
        assertThatThrownBy(() -> lab.checkCanDeactivate("x".repeat(301)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Use no máximo 300 caracteres.");
        assertThat(lab.isActive()).isTrue();
        assertThat(lab.getInactivationReason()).isNull();

        lab.deactivate("Manutenção");
        assertThatThrownBy(() -> lab.checkCanDeactivate("Outro motivo"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço já está inativo.");
    }

    @Test
    void deactivateTwiceIsRefused() {
        lab.deactivate("Manutenção");

        assertThatThrownBy(() -> lab.deactivate("Outro motivo"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço já está inativo.");
        assertThat(lab.getInactivationReason()).isEqualTo("Manutenção");
    }
}
