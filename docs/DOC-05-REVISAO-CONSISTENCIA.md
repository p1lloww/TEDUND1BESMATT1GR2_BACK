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

A pasta possui cinco imagens dos diagramas, permanecendo dentro do limite máximo de dez arquivos PNG/JPEG definido para a DOC-05.

## Organização por módulos

O diagrama consolidado mantém a separação dos módulos definida pela D16:

- `identity`: identidade, autenticação e controle de acesso;
- `academic`: estrutura acadêmica e professores;
- `spaces`: espaços físicos, equipamentos e softwares;
- `requests`: solicitações, reservas e pedidos de instalação;
- `shared.audit`: contrato compartilhado para publicação de eventos;
- `audit`: registro e consulta dos eventos de auditoria.

As entidades de cada módulo permanecem sob responsabilidade do próprio módulo.

## Relacionamentos entre módulos

Os relacionamentos entre módulos são representados por identificadores UUID e contratos públicos.

Não são utilizados relacionamentos JPA, chaves estrangeiras ou referências diretas entre entidades pertencentes a módulos diferentes.

| Módulo consumidor | Contrato utilizado | Módulo responsável | Finalidade |
|---|---|---|---|
| Estrutura Acadêmica | `AccountsApi` | Identidade | Consultar contas associadas a professores e responsáveis |
| Espaços | `AccountsApi` | Identidade | Consultar a identidade do responsável por uma operação |
| Espaços | `AcademicApi` | Estrutura Acadêmica | Consultar centros acadêmicos |
| Solicitações | `AcademicApi` | Estrutura Acadêmica | Consultar dados acadêmicos necessários às solicitações |
| Solicitações | `SpacesApi` | Espaços | Consultar espaços, tipos, equipamentos e softwares |
| Espaços | `SpaceReservationsQuery` | Espaços, com implementação em Solicitações | Consultar reservas para calcular a disponibilidade de um espaço |
| Estrutura Acadêmica | `CenterSpacesQuery` | Estrutura Acadêmica, com implementação em Espaços | Consultar espaços associados a um centro acadêmico |
| Todos os módulos | `AuditEvent` | Contrato compartilhado | Publicar eventos para o módulo de Auditoria |

## Revisão das entidades

As classes marcadas como `<<entity>>` apresentam somente estado e relacionamentos estruturais.

Regras de negócio, validações e operações que precisam consultar outros dados ficam nas classes `<<service>>`, atendendo à RNF022.

Dessa forma, métodos como aprovação, alteração de situação, validação de disponibilidade e verificação de conflitos não permanecem dentro das entidades.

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

- contas, papéis, permissões e autenticação permanecem no módulo `identity`;
- os demais módulos consultam identidades por meio de `AccountsApi`;
- as operações de autenticação ficam em `AuthenticationService`;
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

- `Request` é a base das solicitações;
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

## Resultado da revisão

A revisão confirmou que o diagrama consolidado:

- apresenta uma visão geral dos módulos do sistema;
- representa os relacionamentos entre módulos por UUID;
- utiliza contratos públicos para comunicação entre módulos;
- mantém entidades sem métodos de regra de negócio;
- mantém regras e validações nos serviços do backend;
- representa os contratos usados para evitar dependências cíclicas;
- mantém a responsabilidade pelos tipos compartilhados no módulo proprietário;
- contempla as correções levantadas nas revisões dos diagramas anteriores;
- atende à decisão D16 e à RNF022;
- respeita o limite máximo de dez imagens.

Não foram identificadas inconsistências bloqueantes após a consolidação.