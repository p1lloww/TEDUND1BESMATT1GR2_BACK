# Funções macro por integrante (texto do formulário)

Texto para o campo do formulário de entrega que descreve o que cada integrante fez. Segue a D17: as funções não foram definidas antes; saem dos cards que cada um **entregou** no GitHub Project, por módulo, camada e entregável. Por isso batem com o [Documento de Distribuição de Tarefas](Distribuicao_de_Tarefas_SCEA_GR2.pdf) (artefato 4).

- **Fonte:** GitHub Project "SCEA - TED GR2", em 15/10/2026: 83 cards concluídos de 84. O que falta é o DOC-14, o próprio envio do formulário.
- **Responsável de cada card:** quem entregou, que é o autor da PR que fechou o card (D17).
- **Como ler:** o parágrafo de cada integrante é o texto para o formulário. A lista abaixo dele mostra os cards que sustentam cada frase.
- **Revisão de código:** não é card, então não entra nas contagens. Vem do histórico de revisões das pull requests nos dois repositórios.

| Integrante | Papel | Cards | Onde se concentrou |
|---|---|---:|---|
| Robson Santos | Scrum Master | 36 | Infraestrutura e banco de dados, back-end (Identidade e Acesso, docentes, relatórios e espaços), telas dos módulos, testes ponta a ponta e apresentação, documentos de entrega e revisão das PRs do time |
| Edson Abdon | Desenvolvedor | 16 | Back-end de Solicitações e de Estrutura Acadêmica |
| Matheus Pombo | Desenvolvedor | 14 | Diagramas de Classes, base do front-end e solicitações de software |
| Caique Souza | Desenvolvedor | 9 | Back-end de Espaços, banco de dados e testes do núcleo de reservas |
| Carlos Henrique | Desenvolvedor | 8 | C4 nível 3, auditoria por eventos e perfis de acesso |

## Robson Santos (Scrum Master)

> Scrum Master e revisor: organizou o backlog e o GitHub Project, acompanhou a distribuição diária dos cards e revisou e aprovou as pull requests dos outros integrantes antes do merge. Montou a infraestrutura do projeto (repositórios, banco de dados PostgreSQL no Docker Compose em rede interna e com credencial própria, HTTPS por proxy reverso, envio de e-mail e os pipelines de PR do back e do front) e o esqueleto do monolito modular. No back-end, fez a base de Identidade e Acesso (contas e perfis, login com JWT e convite por e-mail), o cadastro de docentes, os relatórios do administrador e as consultas e a inativação de espaços. No front-end, fez as telas de Espaços, de IES e Centro Acadêmico, dos relatórios, de solicitação de software, do colaborador e dos logs de auditoria. Na documentação, fez o Diagrama de Classes de Identidade, o C4 níveis 1 e 2, a matriz de rastreabilidade, a exportação dos artefatos em PDF e o texto deste formulário. Na qualidade, fez o teste ponta a ponta do fluxo principal com a medição de desempenho, a revisão final de usabilidade (telas no celular, mensagens e confirmações) e os dados e o roteiro da apresentação.

- **Gestão e infraestrutura:** GES-01, GES-02, GES-03, GES-09, GES-10, QUA-07, QUA-08, QUA-02.
- **Banco de dados:** GES-04 (PostgreSQL no Docker Compose, em rede interna, sem porta exposta e com credencial dedicada ao back-end).
- **Back-end:** IDA-01, IDA-02, IDA-07 (Identidade e Acesso); EST-04, EST-09 (Estrutura Acadêmica); ESP-05, ESP-06, ESP-09 (Espaços).
- **Front-end:** ESP-07, ESP-08 (Espaços); EST-07, EST-10 (Estrutura Acadêmica); SOL-14, SOL-15, SOL-16 (Solicitações); AUD-04 (Auditoria).
- **Documentação:** DOC-02 (Diagrama de Classes); DOC-07, DOC-10 (C4); DOC-09, DOC-11 (Requisitos); DOC-12 (Distribuição de Tarefas); DOC-13 (Formulário); QUA-05 (README de execução).
- **Qualidade:** QUA-01 (teste ponta a ponta e desempenho), QUA-06 (revisão final de usabilidade), QUA-04 (dados e roteiro da apresentação).
- **Revisão de código:** revisou e aprovou 42 das 47 pull requests dos outros integrantes mergeadas até 15/10/2026 (37 de 41 no BACK e 5 de 6 no FRONT). A revisão não é um card: aparece no histórico de cada PR.

| Módulos | Camadas | Entregáveis |
|---|---|---|
| Transversal (19), Espaços (5), Estrutura Acadêmica (4), Identidade e Acesso (4), Solicitações (3), Auditoria (1) | Back (9), Front (8), Documentação (8), Infra (7), Qualidade (4) | Sistema (28), C4 (2), Distribuição de Tarefas (2), Requisitos (2), Diagrama de Classes (1), Formulário (1) |

## Edson Abdon

> Desenvolvedor back-end, principalmente dos módulos Solicitações e Estrutura Acadêmica. Fez o ciclo completo da reserva de espaço: cadastrar, editar e cancelar, listar pendentes, aprovar com verificação de sobreposição de horário e controle de concorrência, reprovar com justificativa e confirmar a liberação. Fez os cadastros de IES, Centro Acadêmico e Curso e a conta de acesso do docente. Também fez a autorização por perfil em todos os endpoints, a expiração de sessão e o logout, os logs de auditoria imutáveis com a consulta por filtros e o padrão de API do projeto. No front-end, fez as telas de Curso e Docente.

- **Solicitações (back):** SOL-02, SOL-03, SOL-04, SOL-05, SOL-06, SOL-07.
- **Estrutura Acadêmica:** EST-01, EST-02, EST-03, EST-11 (back); EST-08 (front).
- **Identidade e Acesso (back):** IDA-03, IDA-04.
- **Auditoria (back):** AUD-02, AUD-03.
- **Transversal (back):** GES-06 (padrão de API).

| Módulos | Camadas | Entregáveis |
|---|---|---|
| Solicitações (6), Estrutura Acadêmica (5), Identidade e Acesso (2), Auditoria (2), Transversal (1) | Back (15), Front (1) | Sistema (16) |

## Matheus Pombo

> Responsável pelos Diagramas de Classes (artefato 2): os diagramas de Estrutura Acadêmica, de Espaços e Auditoria e de Solicitações, mais o diagrama consolidado com a revisão de consistência. Montou a base do front-end em Angular (estrutura por módulos, layout responsivo e componentes de formulário) e as telas de login, de definição de senha e as telas do usuário para reservas. No back-end de Solicitações, fez a consulta de disponibilidade, a solicitação de software (cadastro, aprovação e registro da instalação) e os relatórios do colaborador e do usuário em PDF, além do limite de pedidos do "esqueci minha senha".

- **Diagramas de Classes:** DOC-01, DOC-03, DOC-04, DOC-05.
- **Front-end:** GES-07, GES-08 (base); IDA-06, IDA-08 (Identidade e Acesso); SOL-13 (Solicitações).
- **Back-end:** SOL-08, SOL-09, SOL-10, SOL-12 (Solicitações); IDA-10 (Identidade e Acesso).

| Módulos | Camadas | Entregáveis |
|---|---|---|
| Solicitações (6), Identidade e Acesso (3), Transversal (3), Estrutura Acadêmica (1), Espaços (1) | Front (5), Back (5), Documentação (4) | Sistema (10), Diagrama de Classes (4) |

## Caique Souza

> Desenvolvedor back-end, principalmente do módulo Espaços: cadastro, edição e inativação de espaços acadêmicos, os dados do laboratório de informática, a lista de softwares do laboratório e a interface do módulo usada por Solicitações. Fez a base do banco de dados (migrations e convenção de tabelas por módulo) e o modelo das solicitações com os ciclos de status. Fez os testes automatizados do núcleo de reservas (sobreposição de horário e aprovações simultâneas), os logs de IES, Centro Acadêmico, Curso e Turno e o aviso ao administrador quando o e-mail de convite não é enviado.

- **Espaços (back):** ESP-01, ESP-02, ESP-03, ESP-04.
- **Solicitações:** SOL-01 (back); SOL-11 (testes).
- **Banco de dados:** GES-05.
- **Outros módulos (back):** EST-12 (Estrutura Acadêmica); IDA-11 (Identidade e Acesso).

| Módulos | Camadas | Entregáveis |
|---|---|---|
| Espaços (4), Solicitações (2), Estrutura Acadêmica (1), Identidade e Acesso (1), Transversal (1) | Back (8), Qualidade (1) | Sistema (9) |

## Carlos Henrique

> Responsável pelo C4 nível 3 (artefato 3): os diagramas de componentes do back-end e do front-end. No back-end, fez o registro automático de auditoria por eventos publicados pelos módulos, a atribuição e a revogação de perfis, o "esqueci minha senha" com o reenvio de convite pelo administrador, as consultas com filtros da Estrutura Acadêmica e a carga dos dados de teste do cenário. Fez também o teste de arquitetura que impede um módulo de acessar o interior de outro.

- **C4 nível 3:** DOC-06, DOC-08.
- **Back-end:** AUD-01 (Auditoria); IDA-05, IDA-09 (Identidade e Acesso); EST-05, EST-06 (Estrutura Acadêmica).
- **Qualidade:** QUA-03 (limites de módulo, ArchUnit).

| Módulos | Camadas | Entregáveis |
|---|---|---|
| Transversal (3), Identidade e Acesso (2), Estrutura Acadêmica (2), Auditoria (1) | Back (5), Documentação (2), Qualidade (1) | Sistema (6), C4 (2) |

## Conferência de cada integrante

Cada integrante conferiu a própria parte antes do envio do formulário (DOC-14) e concordou com o parágrafo que o descreve, sem pedir mudança.

| Integrante | Conferido |
|---|---|
| Robson Santos | concordou (15/10/2026) |
| Edson Abdon | concordou (15/10/2026) |
| Matheus Pombo | concordou (15/10/2026) |
| Caique Souza | concordou (15/10/2026) |
| Carlos Henrique | concordou (15/10/2026) |

## Como gerar as contagens de novo

`python3 scripts/funcoes_macro.py` (fora dos repositórios, com o Scrum Master) lista os cards concluídos de cada integrante com as contagens por módulo, camada e entregável. Ele lê os mesmos dados do Documento de Distribuição de Tarefas. Se algum card fechar depois de 15/10/2026, as contagens e o parágrafo do responsável são atualizados junto com o PDF do artefato 4.
