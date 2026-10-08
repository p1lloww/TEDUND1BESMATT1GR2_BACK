package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.util.EnumSet;
import java.util.Set;

/**
 * Status of a software installation request and its life cycle (RN024, D03, D11).
 *
 * <pre>
 * PENDING  -> APPROVED | REJECTED | CANCELED
 * APPROVED -> INSTALLED   (the collaborator registers that the installation is done)
 * </pre>
 *
 * REJECTED, CANCELED and INSTALLED are final. The values are stored as text in
 * {@code requests_software_request.status}, so renaming one needs a new migration.
 */
public enum SoftwareRequestStatus {
    PENDING("Pendente"),
    APPROVED("Aprovada"),
    REJECTED("Reprovada"),
    CANCELED("Cancelada"),
    INSTALLED("Instalada");

    private final String label;

    SoftwareRequestStatus(String label) {
        this.label = label;
    }

    /** Name shown to the user (Portuguese, RNF003). */
    public String label() {
        return label;
    }

    /** Statuses this one may move to. A new set is returned on every call. */
    public Set<SoftwareRequestStatus> allowedTargets() {
        return switch (this) {
            case PENDING -> EnumSet.of(APPROVED, REJECTED, CANCELED);
            case APPROVED -> EnumSet.of(INSTALLED);
            case REJECTED, CANCELED, INSTALLED -> EnumSet.noneOf(SoftwareRequestStatus.class);
        };
    }

    public boolean canTransitionTo(SoftwareRequestStatus target) {
        return allowedTargets().contains(target);
    }

    /** @throws BusinessRuleException if the move is not part of the life cycle (RN024) */
    public void requireTransitionTo(SoftwareRequestStatus target) {
        if (!canTransitionTo(target)) {
            throw new BusinessRuleException(
                    "status",
                    "Não é possível alterar a solicitação de software de \"" + label + "\" para \"" + target.label + "\".");
        }
    }
}
