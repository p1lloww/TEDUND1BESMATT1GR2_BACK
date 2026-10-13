# DOC-09 — Matriz de rastreabilidade e consistência

Liga cada requisito do [Documento de Requisitos v1.2](Documento_de_Requisitos_SCEA_v1_2.md) às classes que o implementam, ao componente do modelo C4 em que essas classes ficam e ao diagrama de classes em que aparecem. Serve para seguir um requisito do documento até o código e para conferir que os três artefatos (requisitos, diagramas de classes e C4) contam a mesma história.

## Como ler

Cada linha é um requisito (RF), um requisito não funcional (RNF) ou uma regra de negócio (RN).

- **Classes do back, ou onde é atendido:** as classes do back-end que citam o ID no código (entidade, service, controller, contrato entre módulos e configuração). DTOs e repositórios ficam de fora. Quando o requisito é de arquitetura ou de infraestrutura e não tem classe, a coluna diz onde ele é atendido e conferido.
- **Componente do back (C4):** o componente do [C4 nível 3 do Back-End](c4/c4-nivel3-backend.png) em que as classes ficam. O pacote da classe dá o módulo, e cada módulo é um componente. Quando o requisito é atendido por um contêiner inteiro, vale o [C4 nível 2](c4/c4-nivel2-containers.png).
- **Componente do front (C4):** o componente do [C4 nível 3 do Front-End](c4/c4-nivel3-frontend.png) que tem a tela ou o recurso. Para os RF, é a feature da seção do Documento de Requisitos a que o requisito pertence. Regra de negócio e validação ficam só no back (RNF022), então muitas RN não têm componente no front.
- **Diagrama de classes:** os diagramas em que as classes da linha aparecem.

| Diagrama | Módulo | Arquivo |
|---|---|---|
| DOC-01 | Estrutura Acadêmica | [DOC-01-DIAGRAMA-ESTRUTURA-ACADEMICA.png](DOC-01-DIAGRAMA-ESTRUTURA-ACADEMICA.png) |
| DOC-02 | Identidade e Acesso | [DOC-02-DIAGRAMA-IDENTIDADE.png](DOC-02-DIAGRAMA-IDENTIDADE.png) |
| DOC-03 | Espaços e Auditoria | [DOC-03-DIAGRAMA-ESPACOS-AUDITORIA.png](DOC-03-DIAGRAMA-ESPACOS-AUDITORIA.png) |
| DOC-04 | Solicitações | [DOC-04-DIAGRAMA-SOLICITACOES.png](DOC-04-DIAGRAMA-SOLICITACOES.png) |
| DOC-05 | Visão consolidada | [DOC-05-DIAGRAMA-CLASSES-CONSOLIDADO.png](DOC-05-DIAGRAMA-CLASSES-CONSOLIDADO.png) |

Os diagramas de classes mostram o domínio de cada módulo. As classes de infraestrutura (`SecurityConfig`, `GlobalExceptionHandler`, `TextSanitizer`, `OpenApiConfig` e semelhantes) não estão neles: aparecem no C4, nos componentes "Segurança", "Padrão de API" e "Contratos comuns". Por isso algumas linhas de RNF têm "—" na última coluna.

## Requisitos funcionais (RF)

| ID | Classes do back, ou onde é atendido | Componente do back (C4) | Componente do front (C4) | Diagrama de classes |
|---|---|---|---|---|
| RF001 | `AuthController`, `AuthService` | Identidade e Acesso | Feature identity | DOC-02, DOC-05 |
| RF002 | `Role`, `UserAccount` | Identidade e Acesso | Feature identity | DOC-02, DOC-05 |
| RF003 | `AccountRolesService`, `AuthController`, `AuthService`, `TokenVersionValidator`, `UserAccount` | Identidade e Acesso | Feature identity | DOC-02, DOC-05 |
| RF004 | `Institution`, `InstitutionController`, `InstitutionService` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF005 | `Institution`, `InstitutionService`, `Rector` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF006 | `Institution`, `InstitutionService`, `ProRectorate`, `ProRectorateAppointment` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF007 | `Institution`, `InstitutionService` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF008 | `Institution`, `InstitutionController`, `InstitutionService` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF009 | `AcademicCenter`, `AcademicCenterController`, `AcademicCenterService`, `CenterCoordinator` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF010 | `AcademicCenter`, `AcademicCenterService` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF011 | `AcademicCenter`, `AcademicCenterController`, `AcademicCenterService` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF012 | `Course`, `CourseController`, `CourseCoordinator`, `CourseService`, `Shift`, `ShiftController`, `ShiftService` | Estrutura Acadêmica | Feature academic | DOC-01 |
| RF013 | `Course`, `CourseService` | Estrutura Acadêmica | Feature academic | DOC-01 |
| RF014 | `Course`, `CourseController`, `CourseService` | Estrutura Acadêmica | Feature academic | DOC-01 |
| RF015 | `AccountsApi`, `CreateAccountCommand`, `Professor`, `ProfessorController`, `ProfessorService` | Estrutura Acadêmica, Identidade e Acesso | Feature academic | DOC-01, DOC-02, DOC-05 |
| RF016 | `AccountsApi`, `AccountsApiImpl`, `Professor`, `ProfessorService`, `UserAccount` | Estrutura Acadêmica, Identidade e Acesso | Feature academic | DOC-01, DOC-02, DOC-05 |
| RF017 | `AccountsApi`, `Professor`, `ProfessorService`, `UserAccount` | Estrutura Acadêmica, Identidade e Acesso | Feature academic | DOC-01, DOC-02, DOC-05 |
| RF018 | `Professor`, `ProfessorController`, `ProfessorService`, `ProfessorStatusHistory` | Estrutura Acadêmica | Feature academic | DOC-01, DOC-05 |
| RF019 | `AccountController`, `AccountRolesService`, `AccountsApi`, `TokenVersionValidator`, `UserAccount` | Identidade e Acesso | Feature academic | DOC-01, DOC-02, DOC-05 |
| RF020 | `AcademicCenterController`, `AcademicCenterSpecifications`, `CourseController`, `CourseSpecifications`, `InstitutionController`, `InstitutionService`, `InstitutionSpecifications`, `ProfessorController`, `ProfessorSpecifications`, `TextSearch` | Contratos comuns, Estrutura Acadêmica | Feature academic | DOC-01 |
| RF021 | `AcademicCenterController`, `AcademicCenterService`, `AccountRolesService`, `AuditEvent`, `AuditLog`, `AuditLogRecorder`, `AuthService`, `CourseController`, `CourseService`, `InstalledSoftwareService`, `InstitutionController`, `InstitutionService`, `OperationType`, `ProfessorService`, `ReservationService`, `ShiftService`, `SpaceService`, `SpacesApi` | Auditoria, Contratos comuns, Espaços, Estrutura Acadêmica, Identidade e Acesso, Solicitações | Feature audit | DOC-01, DOC-02, DOC-03, DOC-04, DOC-05 |
| RF022 | `AuditLogController`, `AuditLogQueryService`, `AuditLogSpecifications` | Auditoria | Feature audit | DOC-03 |
| RF023 | `AcademicReportController`, `AcademicReportPdf`, `AcademicReportService`, `AcademicStructureReport` | Estrutura Acadêmica | Feature academic | DOC-01 |
| RF024 | `AcademicReportController`, `AcademicReportPdf`, `AcademicReportService`, `ProfessorsReport` | Estrutura Acadêmica | Feature academic | DOC-01 |
| RF025 | `Space`, `SpaceController`, `SpaceService` | Espaços | Feature spaces | DOC-03, DOC-05 |
| RF026 | `ComputerLab`, `ComputerType`, `ComputerTypeController`, `ComputerTypeService`, `SpaceController`, `SpaceService` | Espaços | Feature spaces | DOC-03, DOC-05 |
| RF027 | `InstalledSoftware`, `InstalledSoftwareController`, `InstalledSoftwareService` | Espaços | Feature spaces | DOC-03 |
| RF028 | `Space`, `SpaceController`, `SpaceService` | Espaços | Feature spaces | DOC-03, DOC-05 |
| RF029 | `AcademicCenterService`, `Space`, `SpaceController`, `SpaceService` | Espaços, Estrutura Acadêmica | Feature spaces | DOC-01, DOC-03, DOC-05 |
| RF030 | `AcademicApi`, `ReservationController`, `ReservationService`, `SpacesApi` | Espaços, Estrutura Acadêmica, Solicitações | Feature requests | DOC-01, DOC-03, DOC-04, DOC-05 |
| RF031 | `Reservation`, `ReservationController`, `ReservationService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF032 | `Reservation`, `ReservationService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF033 | `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF034 | `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF035 | `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF036 | `NewInstalledSoftware`, `SoftwareRequestService`, `SpacesApi` | Espaços, Solicitações | Feature requests | DOC-03, DOC-04, DOC-05 |
| RF037 | `RequestReportController`, `RequestReportService`, `SpaceReportData`, `SpacesApi` | Espaços, Solicitações | Feature requests | DOC-03, DOC-04, DOC-05 |
| RF038 | `ReservationController`, `ReservationService`, `SpaceCatalogController`, `SpaceCatalogService`, `SpaceReservationsQuery` | Espaços, Solicitações | Feature requests, Feature spaces | DOC-03, DOC-04, DOC-05 |
| RF039 | `AcademicApi`, `ProfessorSummary`, `Reservation`, `ReservationController`, `ReservationService` | Estrutura Acadêmica, Solicitações | Feature requests | DOC-01, DOC-03, DOC-04, DOC-05 |
| RF040 | `Reservation`, `ReservationService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF041 | `Reservation`, `ReservationController`, `ReservationService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF042 | `AcademicApi`, `MyRequestsController`, `RequestReportService`, `ReservationService`, `SoftwareRequestService` | Estrutura Acadêmica, Solicitações | Feature requests | DOC-01, DOC-03, DOC-04, DOC-05 |
| RF043 | `Reservation`, `ReservationController`, `ReservationService`, `SpaceReservationsQueryImpl` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF044 | `SoftwareRequestController`, `SoftwareRequestInput`, `SoftwareRequestItem`, `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF045 | `SoftwareRequestInput`, `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF046 | `SoftwareRequestController`, `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RF047 | `RequestReportController`, `RequestReportService`, `SpacesApi` | Espaços, Solicitações | Feature requests | DOC-03, DOC-04, DOC-05 |
| RF048 | `AuthController`, `AuthService`, `CreatedAccount`, `PasswordToken`, `PasswordTokenService`, `UserAccount` | Identidade e Acesso | Feature identity | DOC-02, DOC-05 |
| RF049 | `AccountPasswordController`, `LinkDelivery`, `PasswordResetService`, `ProfessorService` | Estrutura Acadêmica, Identidade e Acesso | Feature academic | DOC-01, DOC-02, DOC-05 |
| RF050 | `AuthController`, `PasswordLinkMailer`, `PasswordResetService`, `SecurityConfig` | Identidade e Acesso, Segurança | Feature identity | DOC-02 |

## Requisitos não funcionais (RNF)

| ID | Classes do back, ou onde é atendido | Componente do back (C4) | Componente do front (C4) | Diagrama de classes |
|---|---|---|---|---|
| RNF001 | Layout responsivo do Angular Material (D37); conferido na revisão de UX (QUA-06) | — | Front-End Application (contêiner); Tema e identidade visual | — |
| RNF002 | — | — | App (shell) e rotas | — |
| RNF003 | `AcademicReportPdf`, `ApiError`, `ApiErrorSecurityHandler`, `BusinessException`, `EmailMessage`, `FieldMessage`, `GlobalExceptionHandler`, `RequestReportPdf`, `ReservationStatus`, `SoftwareRequestStatus` | Contratos comuns, Estrutura Acadêmica, Padrão de API, Segurança, Solicitações | — | DOC-01, DOC-04 |
| RNF004 | `SpaceService` | Espaços | — | DOC-03, DOC-05 |
| RNF005 | `DatePtBrPipe`, `TimePtBrPipe`, `PhonePtBrPipe`, `PhoneMask` e o calendário do Material em português (front) | — | Formatação pt-BR; Tema e identidade visual | — |
| RNF006 | `AcademicReportController`, `AcademicReportPdf`, `AcademicReportService`, `RequestReportController`, `RequestReportPdf` | Estrutura Acadêmica, Solicitações | Feature academic, Feature requests | DOC-01, DOC-04 |
| RNF007 | `AccountPrincipal`, `AuthService`, `AuthenticationConfig`, `SecurityConfig` | Identidade e Acesso, Segurança | — | DOC-02, DOC-05 |
| RNF008 | `AccountUserDetailsService`, `AuthService`, `AuthenticationConfig` | Identidade e Acesso | — | DOC-02, DOC-05 |
| RNF009 | `AuditEvent`, `AuditLogRecorder`, `AuthService`, `AuthenticationConfig`, `EmailMessage`, `InitialAdminSeeder`, `NoSanitization`, `PasswordEncoderConfig`, `PasswordTokenService`, `UserAccount` | Auditoria, Contratos comuns, Identidade e Acesso, Padrão de API | — | DOC-02, DOC-03, DOC-05 |
| RNF010 | `AcademicCenterController`, `AccessProfiles`, `AccountController`, `ApiErrorSecurityHandler`, `CourseController`, `GlobalExceptionHandler`, `InstitutionController`, `ProfessorController`, `SecurityConfig` | Estrutura Acadêmica, Identidade e Acesso, Padrão de API, Segurança | — | — |
| RNF011 | `AuthController`, `SecurityConfig` | Identidade e Acesso, Segurança | — | — |
| RNF012 | Rede interna do compose, sem porta publicada, e credencial só do back (D09, D22); `docs/VERIFICACAO_ACESSO.md` | Banco de Dados (contêiner) | — | — |
| RNF013 | HTTPS terminado no Nginx (D23); `docs/VERIFICACAO_ACESSO.md` | Proxy Reverso (contêiner) | — | — |
| RNF014 | `TokenService`, `TokenVersionValidator` | Identidade e Acesso | — | DOC-02 |
| RNF015 | `AcademicCenterSpecifications`, `AuditLogSpecifications`, `CourseSpecifications`, `InstitutionSpecifications`, `ProfessorSpecifications`, `TextSanitizer`, `TextSearch` | Auditoria, Contratos comuns, Estrutura Acadêmica, Padrão de API | — | — |
| RNF016 | `AuditLog`, `AuditLogController` | Auditoria | — | DOC-03, DOC-05 |
| RNF017 | `Professor`, `ProfessorController`, `ProfessorService` | Estrutura Acadêmica | — | DOC-01, DOC-05 |
| RNF018 | Repositório FRONT inteiro em Angular; C4 níveis 2 e 3 (front) | — | Front-End Application (contêiner) | — |
| RNF019 | Repositório BACK inteiro em Java 21 e Spring Boot; C4 níveis 2 e 3 (back) | Back-End Application (contêiner) | — | — |
| RNF020 | PostgreSQL 17 no compose e migrations Flyway; `docs/BANCO_DE_DADOS.md` | Banco de Dados (contêiner) | — | — |
| RNF021 | REST/JSON em `/api`; `docs/PADRAO_API.md` | Proxy Reverso (contêiner); Padrão de API | Api | — |
| RNF022 | `AcademicCenterController`, `AcademicReportController`, `AccountController`, `AccountPasswordController`, `AuthController`, `CourseController`, `InstalledSoftwareController`, `InstitutionController`, `ProfessorController`, `ReservationController`, `SpaceCatalogController`, `SpaceController` | Espaços, Estrutura Acadêmica, Identidade e Acesso, Solicitações | Componentes compartilhados, Feature requests, Sessão, guards e interceptor | DOC-03 |
| RNF023 | TEDUND1BESMATT1GR2_BACK e TEDUND1BESMATT1GR2_FRONT, privados, com o professor (D12) | Repositórios do GitHub | Repositórios do GitHub | — |
| RNF024 | Medição no teste ponta a ponta (QUA-01) | Back-End Application e Banco de Dados (contêineres) | — | — |
| RNF025 | `ReservationService` | Solicitações | — | DOC-04, DOC-05 |
| RNF026 | `GlobalExceptionHandler`. Chaves estrangeiras e restrições nas migrations Flyway; `docs/BANCO_DE_DADOS.md` | Padrão de API; Banco de Dados (contêiner) | — | — |
| RNF027 | Pacotes `controller`, `service` e `persistence` em cada módulo, conferidos no build pelo ArchUnit (QUA-03) | Todos os módulos | — | — |
| RNF028 | `OpenApiConfig` | Padrão de API | — | — |
| RNF029 | `EmailSender`. SMTP por variáveis de ambiente e Mailpit no compose (D25, D33) | Contratos comuns | — | — |

## Regras de negócio (RN)

| ID | Classes do back, ou onde é atendido | Componente do back (C4) | Componente do front (C4) | Diagrama de classes |
|---|---|---|---|---|
| RN001 | `Institution`, `InstitutionService`, `Rector` | Estrutura Acadêmica | — | DOC-01, DOC-05 |
| RN002 | `Institution`, `InstitutionService`, `ProRectorate`, `ProRectorateAppointment` | Estrutura Acadêmica | — | DOC-01, DOC-05 |
| RN003 | `AcademicApi`, `AcademicCenter`, `AcademicCenterService` | Estrutura Acadêmica | — | DOC-01, DOC-03, DOC-04, DOC-05 |
| RN004 | `AcademicCenter`, `AcademicCenterService`, `CenterCoordinator` | Estrutura Acadêmica | — | DOC-01, DOC-05 |
| RN005 | `Course`, `CourseService` | Estrutura Acadêmica | — | DOC-01 |
| RN006 | `AcademicApi`, `Professor`, `ProfessorService` | Estrutura Acadêmica | — | DOC-01, DOC-03, DOC-04, DOC-05 |
| RN007 | `AcademicCenterService`, `CourseService`, `Institution`, `InstitutionService`, `Space`, `SpaceService` | Espaços, Estrutura Acadêmica | — | DOC-01, DOC-03, DOC-05 |
| RN008 | `AcademicApi`, `AcademicCenter`, `AcademicCenterService`, `ComputerType`, `ComputerTypeService`, `Course`, `CourseService`, `InstalledSoftwareService`, `Institution`, `InstitutionService`, `ProRectorate`, `ProfessorService`, `Shift`, `ShiftService`, `SpaceService`, `SpaceSummary` | Espaços, Estrutura Acadêmica | — | DOC-01, DOC-03, DOC-04, DOC-05 |
| RN009 | `AcademicCenterService`, `Professor`, `ProfessorService`, `ProfessorStatusHistory` | Estrutura Acadêmica | — | DOC-01, DOC-05 |
| RN010 | `AcademicReportController`, `AcademicReportPdf`, `AcademicReportService`, `AcademicStructureReport`, `AccountsApi`, `ProfessorsReport`, `ReportIssuer` | Estrutura Acadêmica, Identidade e Acesso | Feature academic | DOC-01, DOC-02, DOC-05 |
| RN011 | `Space`, `SpaceService`, `SpaceType` | Espaços | Feature spaces | DOC-03, DOC-05 |
| RN012 | `Space`, `SpaceService`, `SpaceStatus` | Espaços | Feature spaces | DOC-03, DOC-05 |
| RN013 | `AcademicApi`, `Space`, `SpaceService` | Espaços, Estrutura Acadêmica | Feature spaces | DOC-01, DOC-03, DOC-04, DOC-05 |
| RN014 | `ComputerLab`, `InstalledSoftware`, `InstalledSoftwareController`, `InstalledSoftwareService`, `LicenseType`, `SoftwareRequestItem`, `SoftwareRequestService`, `SpacesApi` | Espaços, Solicitações | Feature spaces | DOC-03, DOC-04, DOC-05 |
| RN015 | `AcademicApi`, `AccessProfiles`, `AccountsApi`, `InstalledSoftwareController`, `InstalledSoftwareService`, `RequestReportService`, `ReservationController`, `ReservationService`, `Role`, `SoftwareRequestService`, `SpaceActor`, `SpaceActorResolver`, `SpaceController`, `SpaceService`, `SpaceSummary`, `SpacesApi`, `SpacesApiImpl`, `UserAccount` | Espaços, Estrutura Acadêmica, Identidade e Acesso, Segurança, Solicitações | Feature requests, Feature spaces | DOC-01, DOC-02, DOC-03, DOC-04, DOC-05 |
| RN016 | `Reservation`, `ReservationService` | Solicitações | — | DOC-04, DOC-05 |
| RN017 | `Reservation`, `ReservationService` | Solicitações | — | DOC-04, DOC-05 |
| RN018 | `Reservation`, `ReservationService`, `SpaceSummary`, `SpacesApi` | Espaços, Solicitações | — | DOC-03, DOC-04, DOC-05 |
| RN019 | `Reservation`, `ReservationService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RN020 | `Reservation`, `ReservationService`, `SpaceCatalogService`, `SpaceReservationsQuery`, `SpaceReservationsQueryImpl` | Espaços, Solicitações | Feature requests | DOC-03, DOC-04, DOC-05 |
| RN021 | `Reservation`, `ReservationService`, `SoftwareRequestService` | Solicitações | — | DOC-04, DOC-05 |
| RN022 | `Reservation`, `ReservationService`, `SoftwareRequestService` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RN023 | `Reservation`, `ReservationService` | Solicitações | — | DOC-04, DOC-05 |
| RN024 | `Reservation`, `ReservationService`, `ReservationStatus`, `SoftwareRequestService`, `SoftwareRequestStatus` | Solicitações | Feature requests | DOC-04, DOC-05 |
| RN025 | `SoftwareRequestService`, `SpaceSummary`, `SpacesApi` | Espaços, Solicitações | Feature requests | DOC-03, DOC-04, DOC-05 |
| RN026 | `AccountsApi`, `AuditLogRecorder`, `AuthController`, `CreatedAccount`, `PasswordEncoderConfig`, `PasswordLinkRequested`, `PasswordResetService`, `PasswordToken`, `PasswordTokenPurpose`, `PasswordTokenService` | Auditoria, Identidade e Acesso | — | DOC-01, DOC-02, DOC-03, DOC-05 |
| RN027 | `AccountUserDetailsService`, `AccountsApi`, `ConflictException`, `CreateAccountCommand`, `Professor`, `ProfessorService`, `UserAccount` | Estrutura Acadêmica, Identidade e Acesso, Padrão de API | — | DOC-01, DOC-02, DOC-05 |
| RN028 | `AccountStatus`, `AccountUserDetailsService`, `AccountsApi`, `AuthService`, `PasswordResetService`, `PasswordToken`, `PasswordTokenService`, `Professor`, `ProfessorService`, `TokenVersionValidator`, `UserAccount` | Estrutura Acadêmica, Identidade e Acesso | — | DOC-01, DOC-02, DOC-05 |
| RN029 | `AccountsApi`, `CreatedAccount`, `LinkDelivery`, `PasswordLinkMailer`, `PasswordLinkRequested`, `PasswordResetService`, `PasswordTokenService`, `ProfessorService` | Estrutura Acadêmica, Identidade e Acesso | — | DOC-01, DOC-02, DOC-05 |
| RN030 | `AcademicApi`, `ProfessorSummary`, `Reservation`, `ReservationService`, `SoftwareRequestService`, `SpaceCatalogController`, `SpaceCatalogService` | Espaços, Estrutura Acadêmica, Solicitações | Feature requests | DOC-01, DOC-03, DOC-04, DOC-05 |

## Consistência entre os artefatos

Conferência feita em 13/10/2026, comparando os diagramas com o código da `main` dos dois repositórios.

**O que foi conferido**

- Todo requisito do documento (50 RF, 29 RNF e 30 RN) tem classe, tela ou componente nesta matriz.
- Toda classe dos diagramas de classes DOC-01 a DOC-05 existe no código com o mesmo nome, e todo método mostrado existe na classe.
- Todo componente do C4 nível 3 que aponta para uma pasta do front ou um pacote do back aponta para algo que existe.

**Divergências encontradas e corrigidas nos diagramas**

Em todas, o diagrama foi alinhado ao código, que está testado e em uso.

| Onde | Como estava no diagrama | Como é no código (e como ficou) |
|---|---|---|
| DOC-02, DOC-05 | `AuthenticationService`, com `logout(String token)` | `AuthService`, com `logout(UUID accountId)` |
| DOC-02 | `JwtService`, com `issue` e `validate` | `TokenService` emite o token; `TokenVersionValidator` confere a versão do token e a conta a cada requisição |
| DOC-02 | `RoleService` | `AccountRolesService`, com `get`, `grant` e `revoke`, que recebem também o administrador responsável |
| DOC-02 | `PasswordSetupService`, com quatro operações | Dois services: `PasswordTokenService` (gera o link e define a senha) e `PasswordResetService` (esqueci minha senha e envio do link pelo administrador) |
| DOC-02 | Evento `PasswordLinkIssued` e `PasswordLinkMailer.onLinkIssued` | Evento `PasswordLinkRequested`, com `requestedByOwner` e `delivery`; o `PasswordLinkMailer` tem `on` e `onOwnerRequest` (D34) |
| DOC-02 | `TokenPurpose`; `PasswordToken` associado a `UserAccount`, com `issue`, `isUsable` e `markUsed` | `PasswordTokenPurpose`; `PasswordToken` guarda o `accountId`, é criado pelo construtor e tem `isPending` e `use` |
| DOC-03, DOC-05 | `AuditLogService`, que gravava e consultava | `AuditLogRecorder` grava os eventos; `AuditLogQueryService` consulta com filtros e paginação |
| DOC-04, DOC-05 | Classe abstrata `Request`, mãe de `Reservation` e `SoftwareRequest`, com `isPending` | Não existe classe-mãe: `Reservation` e `SoftwareRequest` são entidades independentes (D03), cada uma com os campos do solicitante e da análise |
| DOC-04, DOC-05 | Transições sem o instante (`approve(reviewerId)`, `install()`) | As transições recebem o instante do relógio da aplicação (`approve(reviewerProfessorId, now)`, `install(now)`) |
| C4 nível 3 do front | Componente `FormField` em `shared/components/form-field` | A pasta não existe: os campos são do Angular Material (D37), com a diretiva `FieldErrors` e `field-messages.ts`. Entrou também o componente "Tema e identidade visual" (`core/theme` e `core/material`) |
| `GUIA_DO_SISTEMA.md` | Glossário com `TokenPurpose` | `PasswordTokenPurpose` |

## Como conferir de novo

A matriz e a conferência saem do script `scripts/rastreabilidade.py`, que fica fora dos repositórios (com o Scrum Master). O comando `verificar` acusa requisito sem classe, classe ou método de diagrama que não existe no código e componente do C4 que aponta para pasta inexistente; o comando `gerar` reescreve as três tabelas deste arquivo. Os textos fora das tabelas são mantidos à mão no modelo do script.
