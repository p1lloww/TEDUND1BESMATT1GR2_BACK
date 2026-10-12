package br.edu.ucsal.as.scea.requests.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Space reservation requests (RF039 to RF042). Internal to the Requests module (D16). */
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    /** Requests with the status for any of the spaces, e.g. the pending ones of a CA (RF030, SOL-04). */
    Page<Reservation> findByStatusAndSpaceIdIn(ReservationStatus status, Collection<UUID> spaceIds, Pageable pageable);

    /** Every request of the professor, of any status (RF042, SOL-04). */
    List<Reservation> findByRequesterProfessorId(UUID requesterProfessorId);
}
