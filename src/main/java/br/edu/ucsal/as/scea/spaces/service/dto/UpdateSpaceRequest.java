package br.edu.ucsal.as.scea.spaces.service.dto;

/**
 * New data of an academic space (RF028). The CA (RN013) and the type (D29) are fixed after
 * registration, so they are not part of the edition.
 */
public record UpdateSpaceRequest(
        String acronym,
        String name,
        String description,
        int capacity,
        String location) {
}
