package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.util.EnumSet;
import java.util.Set;

/**
 * Status of a space reservation request and its life cycle (RN024, D11).
 *
 * <pre>
 * PENDING  -> APPROVED | REJECTED | CANCELED
 * APPROVED -> FINISHED   (after the author confirms the release of the space)
 * </pre>
 *
 * REJECTED, CANCELED and FINISHED are final. The values are stored as text in
 * {@code requests_reservation.status}, so renaming one needs a new migration.
 */
public enum ReservationStatus {
    PENDING("Pendente"),
    APPROVED("Aprovada"),
    REJECTED("Reprovada"),
    CANCELED("Cancelada"),
    FINISHED("Finalizada");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    /** Name shown to the user (Portuguese, RNF003). */
    public String label() {
        return label;
    }

    /** Statuses this one may move to. A new set is returned on every call. */
    public Set<ReservationStatus> allowedTargets() {
        return switch (this) {
            case PENDING -> EnumSet.of(APPROVED, REJECTED, CANCELED);
            case APPROVED -> EnumSet.of(FINISHED);
            case REJECTED, CANCELED, FINISHED -> EnumSet.noneOf(ReservationStatus.class);
        };
    }

    public boolean canTransitionTo(ReservationStatus target) {
        return allowedTargets().contains(target);
    }

    /** @throws BusinessRuleException if the move is not part of the life cycle (RN024) */
    public void requireTransitionTo(ReservationStatus target) {
        if (!canTransitionTo(target)) {
            throw new BusinessRuleException(
                    "status",
                    "Não é possível alterar a solicitação de reserva de \"" + label + "\" para \"" + target.label + "\".");
        }
    }
}
