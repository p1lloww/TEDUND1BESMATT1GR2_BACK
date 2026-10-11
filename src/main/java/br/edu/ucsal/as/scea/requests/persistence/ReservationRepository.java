package br.edu.ucsal.as.scea.requests.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Space reservation requests (RF039). Internal to the Requests module (D16). */
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {
}
