package br.edu.ucsal.as.scea.spaces.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Configurable list of computer types (D04, ESP-02). */
public interface ComputerTypeRepository extends JpaRepository<ComputerType, UUID> {

    boolean existsByNameIgnoreCase(String name);

    List<ComputerType> findAllByOrderByNameAsc();

    List<ComputerType> findByStatusOrderByNameAsc(SpaceStatus status);
}
