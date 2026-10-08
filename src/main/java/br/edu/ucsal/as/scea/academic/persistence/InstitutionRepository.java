package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence of {@link Institution}. Rectors and pro-rectorates are saved with it (composition,
 * DOC-01), so they have no repository of their own. Derived queries only: always parameterized (RNF015).
 */
public interface InstitutionRepository extends JpaRepository<Institution, UUID> {

    boolean existsByAcronymIgnoreCase(String acronym);

    boolean existsByAcronymIgnoreCaseAndIdNot(String acronym, UUID id);

    List<Institution> findAllByOrderByAcronymAsc();

    List<Institution> findByStatusOrderByAcronymAsc(RegistrationStatus status);
}
