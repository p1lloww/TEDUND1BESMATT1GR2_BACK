package br.edu.ucsal.as.scea.identity.service;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;
import java.util.UUID;

/**
 * The account as Spring Security sees it during the login (RNF007): the {@link User} fields plus
 * the account id, which becomes the subject of the token (D15: the login e-mail can change, the id
 * cannot).
 */
class AccountPrincipal extends User {

    private final UUID accountId;

    AccountPrincipal(UUID accountId, String login, String passwordHash, boolean enabled,
                     Collection<? extends GrantedAuthority> authorities) {
        super(login, passwordHash, enabled, true, true, true, authorities);
        this.accountId = accountId;
    }

    UUID getAccountId() {
        return accountId;
    }
}
