package br.edu.ucsal.as.scea.academic.api;

import java.util.UUID;

/**
 * Porta definida em Estrutura Acadêmica e implementada pelo módulo Espaços (D28, inversão de
 * dependência como a D18): assim academic não depende de spaces.
 */
public interface CenterSpacesQuery {

    /** Indica se o centro acadêmico ainda tem espaço ativo. */
    boolean hasActiveSpaces(UUID centerId);
}
