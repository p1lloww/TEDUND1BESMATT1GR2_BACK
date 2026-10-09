package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Persistence of {@link Professor}. Minimal version created by EST-02 (coordinator lookup, D28 check);
 * EST-04 adds the queries of the professor registration.
 */
public interface ProfessorRepository extends JpaRepository<Professor, UUID> {

    /** Active professors of a CA, which block its deactivation (D28). */
    long countByCenterIdAndStatus(UUID centerId, RegistrationStatus status);
}
