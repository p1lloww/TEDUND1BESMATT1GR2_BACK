package br.edu.ucsal.as.scea.spaces.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Computer lab data; the key is the id of the space ({@code space_id}). */
public interface ComputerLabRepository extends JpaRepository<ComputerLab, UUID> {
}
