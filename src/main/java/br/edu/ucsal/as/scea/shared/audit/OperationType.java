package br.edu.ucsal.as.scea.shared.audit;

/** Types of operation that must be audited (RF021). */
public enum OperationType {
    /** Login, failed login, password definition and password reset (D25). */
    AUTHENTICATION,
    CREATE,
    UPDATE,
    DEACTIVATE,
    APPROVE,
    REJECT
}
