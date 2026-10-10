package br.edu.ucsal.as.scea.academic.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Public API of the Academic Structure module for the other modules (D16, DOC-01).
 *
 * <p>Spaces and Requests use it to restrict the user to the spaces of their own IES (RN030, D26)
 * and the collaborator to the spaces of their own CA (RN015).
 */
public interface AcademicApi {

    /**
     * IES of an Academic Center (RN003, RN030, D26). The IES of a CA does not change (D27).
     *
     * @return empty when the CA does not exist
     */
    Optional<UUID> findCenterInstitutionId(UUID centerId);

    /**
     * Whether the Academic Center exists and is active (RN008, RN013). Spaces uses it before
     * linking a new space to a CA (ESP-01).
     */
    boolean isCenterActive(UUID centerId);

    /**
     * Academic Center of an active professor (RN006). Spaces uses it to find the CA of the
     * logged-in collaborator (RN015).
     *
     * @return empty when the professor does not exist or is inactive
     */
    Optional<UUID> findActiveProfessorCenterId(UUID professorId);
}
