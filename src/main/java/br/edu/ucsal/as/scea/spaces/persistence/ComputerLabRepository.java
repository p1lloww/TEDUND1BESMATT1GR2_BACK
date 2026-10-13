package br.edu.ucsal.as.scea.spaces.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Computer lab data; the key is the id of the space ({@code space_id}). */
public interface ComputerLabRepository extends JpaRepository<ComputerLab, UUID> {

    /** Computer labs among the spaces, with the computer type loaded in the same query (ESP-06). */
    @Query("select l from ComputerLab l join fetch l.computerType where l.spaceId in :spaceIds")
    List<ComputerLab> findWithComputerTypeBySpaceIdIn(Collection<UUID> spaceIds);
}
