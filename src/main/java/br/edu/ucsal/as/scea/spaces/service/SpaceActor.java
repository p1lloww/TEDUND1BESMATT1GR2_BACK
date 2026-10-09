package br.edu.ucsal.as.scea.spaces.service;

import java.util.UUID;

/**
 * Quem está operando: a conta (para a auditoria) e o centro acadêmico do colaborador (RN015).
 * Na S1 o controller/teste monta este valor com um dublê; a ligação real vem com EST-04 e IDA-07.
 */
public record SpaceActor(UUID accountId, UUID centerId) {
}
