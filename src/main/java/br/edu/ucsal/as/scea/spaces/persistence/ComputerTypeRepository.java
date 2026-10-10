package br.edu.ucsal.as.scea.spaces.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComputerTypeRepository extends JpaRepository<ComputerType, UUID> {

    boolean existsByNameIgnoreCase(String name);

    List<ComputerType> findAllByOrderByNameAsc();

    List<ComputerType> findByStatusOrderByNameAsc(SpaceStatus status);
}
