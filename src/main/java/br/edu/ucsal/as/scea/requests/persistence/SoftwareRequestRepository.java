package br.edu.ucsal.as.scea.requests.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Software installation requests (RF044 to RF047). Internal to the Requests module (D16). */
public interface SoftwareRequestRepository extends JpaRepository<SoftwareRequest, UUID> {

    /**
     * The request, locked for writing until the end of the transaction (D36): the author editing or
     * cancelling it and a collaborator reviewing it run one after the other. Every use case that changes
     * a request reads it through here, never through {@code findById}.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from SoftwareRequest r where r.id = :id")
    Optional<SoftwareRequest> findByIdForUpdate(UUID id);

    /** Every request of the professor, of any status (RF042, SOL-04). */
    List<SoftwareRequest> findByRequesterProfessorId(UUID requesterProfessorId);

    /** Requests with the status for any of the laboratories of the collaborator's CA (RF033, RN015). */
    Page<SoftwareRequest> findByStatusAndComputerLabIdIn(SoftwareRequestStatus status,
                                                         List<UUID> computerLabIds,
                                                         Pageable pageable);
}
