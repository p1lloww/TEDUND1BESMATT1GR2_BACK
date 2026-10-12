package br.edu.ucsal.as.scea.requests.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Software installation requests (RF044 to RF047). Internal to the Requests module (D16). */
public interface SoftwareRequestRepository extends JpaRepository<SoftwareRequest, UUID> {

    /** Every request of the professor, of any status (RF042, SOL-04). */
    List<SoftwareRequest> findByRequesterProfessorId(UUID requesterProfessorId);
}
