package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Persistence of {@link Institution}. Derived queries only: always parameterized (RNF015). */
public interface InstitutionRepository extends JpaRepository<Institution, UUID> {

    boolean existsByAcronymIgnoreCase(String acronym);

    boolean existsByAcronymIgnoreCaseAndIdNot(String acronym, UUID id);

    List<Institution> findAllByOrderByAcronymAsc();

    List<Institution> findByStatusOrderByAcronymAsc(Status status);
}
