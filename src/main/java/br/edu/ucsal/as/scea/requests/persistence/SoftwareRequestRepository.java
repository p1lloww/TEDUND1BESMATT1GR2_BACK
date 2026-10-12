package br.edu.ucsal.as.scea.requests.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Software installation requests (RF044). Internal to the Requests module (D16). */
public interface SoftwareRequestRepository extends JpaRepository<SoftwareRequest, UUID> {
}
