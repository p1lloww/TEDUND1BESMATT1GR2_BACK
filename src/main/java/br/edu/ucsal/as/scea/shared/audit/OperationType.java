package br.edu.ucsal.as.scea.shared.audit;

/** Types of operation that must be audited (RF021). */
public enum OperationType {
    /** Login, failed login and password change (D15). */
    AUTHENTICATION,
    CREATE,
    UPDATE,
    DEACTIVATE,
    APPROVE,
    REJECT
}
