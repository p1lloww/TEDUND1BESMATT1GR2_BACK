# DOC-05 — Revisão de consistência dos diagramas de classes

## Objetivo

Este documento registra a revisão de consistência dos diagramas de classes dos módulos do SCEA e acompanha o diagrama consolidado da visão geral do sistema.

Foram analisados os seguintes artefatos:

- DOC-01 — Estrutura Acadêmica;
- DOC-02 — Identidade e Acesso;
- DOC-03 — Espaços e Auditoria;
- DOC-04 — Solicitações;
- DOC-05 — Diagrama de Classes Consolidado.

## Arquivos relacionados

- `DOC-01-DIAGRAMA-ESTRUTURA-ACADEMICA.mmd`
- `DOC-02-DIAGRAMA-IDENTIDADE.mmd`
- `DOC-03-DIAGRAMA-ESPACOS-AUDITORIA.mmd`
- `DOC-04-DIAGRAMA-SOLICITACOES.mmd`
- `DOC-05-DIAGRAMA-CLASSES-CONSOLIDADO.mmd`
- `DOC-05-DIAGRAMA-CLASSES-CONSOLIDADO.png`

O Diagrama de Classes tem cinco imagens (DOC-01 a DOC-05), dentro do limite máximo de dez arquivos PNG/JPEG definido para a DOC-05.

O DOC-05 é uma visão resumida: mostra as entidades principais, os services que cruzam módulos e os contratos públicos. Atributos, métodos e classes internas completos (por exemplo `Course`, coordenadores, `Rector`, `ProRectorate`, `Shift`, `PasswordToken`, `ComputerType` e `InstalledSoftware`) estão nos DOC-01 a DOC-04.

## Organização por módulos

O diagrama consolidado mantém a separação dos módulos definida pela D16:

- `identity`: contas, perfis (`Role`) e autenticação;
- `academic`: estrutura acadêmica e professores;
- `spaces`: espaços acadêmicos, laboratórios de informática, tipos de computador e softwares instalados;
- `requests`: solicitações, reservas e pedidos de instalação;
- `shared.audit`: contrato compartilhado para publicação de eventos;
- `audit`: registro e consulta dos eventos de auditoria.

As entidades de cada módulo permanecem sob responsabilidade do próprio módulo.

## Relacionamentos entre módulos

Os relacionamentos entre módulos são representados por identificadores UUID e contratos públicos.

Não são utilizados relacionamentos JPA, chaves estrangeiras ou referências diretas entre entidades pertencentes a módulos diferentes. Dentro do mesmo módulo as entidades usam associações JPA normalmente (por exemplo `Professor` → `AcademicCenter` → `Institution`), como no DOC-01 e no código; a D16 restringe apenas o acesso entre módulos.

| Módulo consumidor | Contrato utilizado | Módulo responsável | Finalidade |
|---|---|---|---|
| Estrutura Acadêmica | `AccountsApi` | Identidade | Criar a conta do docente, atualizar o login e inativar a conta (D15) |
| Estrutura Acadêmica | `AccountsApi` | Identidade | Obter o `professorId` da conta autenticada, para devolver ao Espaços o CA do docente (`findActiveAccountCenterId`) |
| Espaços | `AcademicApi` | Estrutura Acadêmica | Consultar centros acadêmicos |
| Solicitações | `AcademicApi` | Estrutura Acadêmica | Consultar dados acadêmicos necessários às solicitações: docente e CA da conta, IES do CA e nomes dos solicitantes das listas (`findProfessors`) |
| Solicitações | `SpacesApi` | Espaços | Consultar o espaço (`findSpace`), listar os espaços de um CA para as pendentes do colaborador (`findSpaceIdsOfCenter`) e registrar o software instalado (`registerInstalledSoftware`) |
| Espaços | `SpaceReservationsQuery` | Espaços, com implementação em Solicitações | Consultar reservas para calcular a disponibilidade de um espaço |
| Estrutura Acadêmica | `CenterSpacesQuery` | Estrutura Acadêmica, com implementação em Espaços | Consultar espaços associados a um centro acadêmico |
| Todos os módulos | `AuditEvent` | Contrato compartilhado | Publicar eventos para o módulo de Auditoria |

## Revisão das entidades

As entidades seguem a D24 (06/10/2026): a entidade cuida do próprio estado, e o service cuida do que depende de outros registros ou de outros módulos.

- **Na entidade:** métodos que usam só os dados da própria entidade e das partes que ela compõe, como `approve`, `reject`, `cancel`, `confirmRelease` e `overlaps` em `Reservation`; `approve`, `reject`, `cancel` e `install` em `SoftwareRequest`; `deactivate` em `Professor`, `Space` e `UserAccount`.
- **No service:** o que precisa de outros registros ou de outro módulo, como o conflito de horário (RN019), a verificação de que o espaço existe e está ativo, a criação da conta do docente (D15) e a publicação do `AuditEvent`.

Isso não contraria a RNF022, porque a entidade também está no back-end. O DOC-05 mostra apenas as transições de status principais; a lista completa de métodos está nos DOC-01 a DOC-04.

## Estrutura Acadêmica

A revisão do módulo de Estrutura Acadêmica confirmou que:

- o histórico de situação do professor é representado por `ProfessorStatusHistory`;
- a nova situação do professor fica registrada no histórico;
- o responsável pela alteração é representado por `changedByAccountId: UUID`;
- a referência ao responsável pertence ao módulo de Identidade e não cria relacionamento direto entre entidades;
- o coordenador de curso permanece opcional;
- a associação entre centros acadêmicos e espaços ocorre por meio do contrato `CenterSpacesQuery`.

## Identidade e Acesso

A revisão do módulo de Identidade e Acesso confirmou que:

- contas, perfis (`Role`) e autenticação permanecem no módulo `identity`;
- os demais módulos consultam identidades por meio de `AccountsApi`;
- as operações de autenticação ficam em `AuthService`;
- eventos relevantes de autenticação podem ser publicados como `AuditEvent`;
- nenhum módulo externo acessa diretamente as entidades internas de Identidade.

## Espaços e Auditoria

A revisão dos módulos de Espaços e Auditoria confirmou que:

- `SpaceStatus` possui os valores `ACTIVE` e `INACTIVE`;
- a disponibilidade não é armazenada como estado fixo do espaço;
- a disponibilidade é calculada considerando as reservas;
- `Space` possui o atributo `inactivationReason` para registrar o motivo da inativação;
- a consulta de reservas utiliza o contrato `SpaceReservationsQuery`;
- o contrato é implementado pelo módulo de Solicitações, conforme a D18;
- eventos publicados pelos módulos são registrados pelo módulo de Auditoria.

## Solicitações

A revisão do módulo de Solicitações confirmou que:

- não há classe-mãe das solicitações: `Reservation` e `SoftwareRequest` são entidades independentes (D03);
- `Reservation` representa solicitações de reserva;
- `SoftwareRequest` representa solicitações de instalação de software;
- os ciclos de situação permanecem representados nos tipos correspondentes;
- o módulo implementa a consulta de reservas definida por `SpaceReservationsQuery`;
- a integração relacionada à instalação de software utiliza `SpacesApi`;
- `SpaceType` e `LicenseType` pertencem à API pública do módulo de Espaços;
- o módulo de Solicitações utiliza esses tipos sem criar definições duplicadas.

## Prevenção de dependências cíclicas

Os contratos de consulta são declarados pelo módulo que necessita da informação e implementados pelo módulo que possui os dados necessários.

Esse modelo permite que:

- Estrutura Acadêmica consulte espaços sem depender diretamente das entidades de Espaços;
- Espaços consulte reservas sem depender diretamente das entidades de Solicitações;
- as integrações permaneçam explícitas;
- ciclos entre módulos sejam evitados.

## Auditoria

Os módulos publicam eventos utilizando `AuditEvent`.

O módulo de Auditoria consome esses eventos e mantém o registro das operações, sem exigir que os módulos de negócio conheçam suas entidades internas.

## Divergências encontradas e tratamento

| Divergência | Onde | Tratamento |
|---|---|---|
| O consolidado representava `Professor → AcademicCenter → Institution` por UUID, mas o DOC-01 e o código (`Professor.center`, `@ManyToOne`) usam associação JPA dentro do módulo | DOC-05 × DOC-01 | Corrigido no DOC-05: associações dentro do módulo como no DOC-01 |
| A primeira versão desta revisão dizia que as entidades ficavam sem métodos de regra de negócio, contrariando a D24 | DOC-05 | Corrigido: seção "Revisão das entidades" e principais transições de status no diagrama |
| `SpaceService.create`, `update` e `deactivate` sem o parâmetro `SpaceActor` | DOC-05 × DOC-03 e código | Corrigido no DOC-05 |
| `ProfessorService.create` devolvendo `ProfessorResponse` em vez de `CreatedProfessorResponse` | DOC-05 × DOC-01 | Corrigido no DOC-05 |
| A seta `ProfessorService → AccountsApi` não mencionava a inativação da conta (`deactivateAccount`, D15) | DOC-05 × DOC-02 | Corrigido no DOC-05 |
| O DOC-02 chama o serviço de login de `AuthenticationService`; no código a classe é `AuthService` | DOC-02 × código | Corrigido no DOC-02 e no DOC-05 em 13/10/2026 (DOC-09) |
| Outras divergências de nome entre os diagramas e o código (`Request` abstrata, `AuditLogService`, `JwtService`, `RoleService`, `PasswordSetupService`) | DOC-02 a DOC-05 × código | Corrigidas em 13/10/2026; a lista completa está no [DOC-09](DOC-09-MATRIZ-RASTREABILIDADE.md) |
| `SpacesApi` e `SpaceReservationsQuery` ainda não existem no código; `AccountsApi` no código tem só `createForProfessor` e `findProfessorId` | DOC-03, DOC-04 × código | Esperado: os contratos entram com os cards que os usam. `SpacesApi` entrou no ESP-04 e `SpaceReservationsQuery` (só `futureApprovedReservations`) no ESP-05; `reservedPeriods` entrou no ESP-06, em lote e por intervalo de datas |

## Resultado da revisão

A revisão confirmou que o diagrama consolidado:

- apresenta uma visão geral dos módulos do sistema;
- representa os relacionamentos entre módulos por UUID, sem associação JPA entre módulos;
- mantém as associações JPA dentro do mesmo módulo, como nos diagramas de cada módulo;
- utiliza contratos públicos para comunicação entre módulos;
- segue a D24: transições de status na entidade, regras que dependem de outros registros ou módulos no service;
- representa os contratos usados para evitar dependências cíclicas (D18 e D28);
- mantém a responsabilidade pelos tipos compartilhados no módulo proprietário;
- contempla as correções levantadas nas revisões dos diagramas anteriores;
- atende à decisão D16 e à RNF022;
- respeita o limite máximo de dez imagens.

As divergências entre os diagramas foram corrigidas no DOC-05. Restam as diferenças com o código listadas acima, que não bloqueiam o artefato.
