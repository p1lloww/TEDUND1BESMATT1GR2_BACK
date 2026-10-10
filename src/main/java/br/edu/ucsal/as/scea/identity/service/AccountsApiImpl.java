package br.edu.ucsal.as.scea.identity.service;

import br.edu.ucsal.as.scea.identity.api.AccountsApi;
import br.edu.ucsal.as.scea.identity.api.CreateAccountCommand;
import br.edu.ucsal.as.scea.identity.api.CreatedAccount;
import br.edu.ucsal.as.scea.identity.persistence.UserAccount;
import br.edu.ucsal.as.scea.identity.persistence.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Implementation of {@link AccountsApi}. Creating the account, updating the login and blocking it
 * are still only the contract, called by the professor registration (EST-04): the logic is IDA-07.
 */
@Service
class AccountsApiImpl implements AccountsApi {

    private final UserAccountRepository accounts;

    AccountsApiImpl(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public CreatedAccount createForProfessor(CreateAccountCommand command) {
        throw new UnsupportedOperationException("Not implemented yet (IDA-07)");
    }

    @Override
    public void updateLogin(UUID professorId, String newEmail) {
        throw new UnsupportedOperationException("Not implemented yet (IDA-07)");
    }

    @Override
    public void deactivateAccount(UUID professorId) {
        throw new UnsupportedOperationException("Not implemented yet (IDA-07)");
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findProfessorId(UUID accountId) {
        return accounts.findById(accountId).flatMap(UserAccount::getProfessorId);
    }
}
