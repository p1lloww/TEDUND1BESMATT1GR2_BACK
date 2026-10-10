package br.edu.ucsal.as.scea.spaces.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** A chave é o id do espaço ({@code space_id}). */
public interface ComputerLabRepository extends JpaRepository<ComputerLab, UUID> {
}
