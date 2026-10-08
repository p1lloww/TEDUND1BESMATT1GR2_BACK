package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence of {@link ProRectorateAppointment}. */
public interface ProRectorateAppointmentRepository extends JpaRepository<ProRectorateAppointment, UUID> {

    Optional<ProRectorateAppointment> findByProRectorateIdAndEndedAtIsNull(UUID proRectorateId);

    List<ProRectorateAppointment> findByProRectorateIdInOrderByStartedAtDesc(Collection<UUID> proRectorateIds);
}
