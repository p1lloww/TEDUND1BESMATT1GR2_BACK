package br.edu.ucsal.as.scea.identity.service;

import br.edu.ucsal.as.scea.identity.persistence.PasswordTokenPurpose;
import br.edu.ucsal.as.scea.identity.persistence.UserAccount;
import br.edu.ucsal.as.scea.identity.persistence.UserAccountRepository;
import br.edu.ucsal.as.scea.identity.service.dto.ForgotPasswordRequest;
import br.edu.ucsal.as.scea.identity.service.dto.PasswordLinkResponse;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Requests for a password link: the person's own "forgot my password" (RF050) and the
 * administrator's resend of the invitation or reset link (RF049). The link itself is made and
 * e-mailed by {@link PasswordTokenService} and {@link PasswordLinkMailer} (D25, RN026, RN029); the
 * conclusion is audited when the password is defined. The administrator never sees the token or
 * the password.
 */
@Service
public class PasswordResetService {

    static final String INACTIVE_ACCOUNT =
            "A conta está inativa e não recebe link de senha.";
    static final String RESULT_REQUESTED = "PASSWORD_LINK_REQUESTED";

    private static final Duration FORGOT_PASSWORD_INTERVAL =
            Duration.ofMinutes(1);

    private final UserAccountRepository accounts;
    private final PasswordTokenService passwordTokens;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    private final ConcurrentMap<String, Instant> lastForgotPasswordRequests =
            new ConcurrentHashMap<>();

    PasswordResetService(
            UserAccountRepository accounts,
            PasswordTokenService passwordTokens,
            ApplicationEventPublisher events,
            Clock clock
    ) {
        this.accounts = accounts;
        this.passwordTokens = passwordTokens;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Sends a reset link when there is an active account with the e-mail (RF050). Returns nothing
     * and never fails for an unknown or inactive account, so the answer is the same in every case
     * and does not reveal which e-mails are registered (RN028, RN029).
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.email()
                .strip()
                .toLowerCase(Locale.ROOT);

        accounts.findByLoginIgnoreCase(email)
                .filter(UserAccount::isActive)
                .filter(account -> acceptForgotPasswordRequest(email))
                .ifPresent(account ->
                        request(account, PasswordTokenPurpose.RESET, null));
    }

    /**
     * Administrator's request (RF049): an account that has not defined the password gets the
     * invitation again, one that has gets a reset link. An inactive account gets none (RN028).
     */
    @Transactional
    public PasswordLinkResponse sendLink(
            UUID accountId,
            UUID administratorId
    ) {
        UserAccount account = accounts.findById(accountId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Conta de acesso não encontrada."));

        if (!account.isActive()) {
            throw new BusinessRuleException(INACTIVE_ACCOUNT);
        }

        PasswordTokenPurpose purpose = account.hasPassword()
                ? PasswordTokenPurpose.RESET
                : PasswordTokenPurpose.INVITE;

        request(account, purpose, administratorId);
        return new PasswordLinkResponse(purpose);
    }

    private boolean acceptForgotPasswordRequest(String email) {
        Instant now = clock.instant();
        AtomicBoolean accepted = new AtomicBoolean(false);

        lastForgotPasswordRequests.compute(
                email,
                (ignored, previousRequest) -> {
                    boolean intervalFinished =
                            previousRequest == null
                                    || !now.isBefore(
                                            previousRequest.plus(
                                                    FORGOT_PASSWORD_INTERVAL));

                    if (intervalFinished) {
                        accepted.set(true);
                        return now;
                    }

                    return previousRequest;
                }
        );

        return accepted.get();
    }

    /**
     * Issues the link (revoking the open ones) and audits the request, without the token (D25).
     */
    private void request(
            UserAccount account,
            PasswordTokenPurpose purpose,
            UUID requestedBy
    ) {
        passwordTokens.issue(account, purpose);

        events.publishEvent(
                new AuditEvent(
                        requestedBy,
                        clock.instant(),
                        OperationType.AUTHENTICATION,
                        AuthService.ENTITY_TYPE,
                        account.getId(),
                        Map.of(),
                        Map.of(
                                "result", RESULT_REQUESTED,
                                "purpose", purpose.name(),
                                "requestedBy",
                                requestedBy == null
                                        ? "OWNER"
                                        : "ADMINISTRATOR"
                        )
                )
        );
    }
}