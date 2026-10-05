package br.edu.ucsal.as.scea.identity.service;

import br.edu.ucsal.as.scea.identity.api.AccountsApi;
import br.edu.ucsal.as.scea.identity.api.CreateAccountCommand;
import br.edu.ucsal.as.scea.identity.api.CreatedAccount;
import org.springframework.stereotype.Service;

/** Implementation of {@link AccountsApi}. Only the contract exists for now: the logic is IDA-07. */
@Service
class AccountsApiImpl implements AccountsApi {

    @Override
    public CreatedAccount createForProfessor(CreateAccountCommand command) {
        throw new UnsupportedOperationException("Not implemented yet (IDA-07)");
    }
}
