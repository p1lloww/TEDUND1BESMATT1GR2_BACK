# TEDUND1BESMATT1GR2_BACK

Back-end do **SCEA — Sistema de Controle de Espaços Acadêmicos** (TED de Arquitetura de Software, UCSal, grupo 2). O front-end Angular fica no repositório `TEDUND1BESMATT1GR2_FRONT`.

| | |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 4.1 (Spring MVC, Bean Validation) |
| Build | Maven (wrapper incluso: `./mvnw`) |
| Banco | PostgreSQL 17 (Docker Compose) |
| Comunicação | REST/JSON (RNF021) |

## Documentação

Leia antes de codar:

- [Documento de Requisitos](docs/Documento_de_Requisitos_SCEA_v1_2.md): RF, RNF e RN. Os IDs são citados nas issues e no código. A versão para entrega é o [PDF](docs/Documento_de_Requisitos_SCEA_v1_2.pdf), gerado a partir do `.md`.
- [Decisões](docs/DECISOES.md): decisões D01 em diante sobre ambiguidades do cenário, arquitetura e processo.
- [Modelo C4](docs/c4/README.md): arquitetura nos níveis 1 a 3 (contexto, contêineres e componentes). A versão para entrega é o [PDF](docs/c4/C4_SCEA.pdf), gerado a partir dos diagramas.
- [Distribuição de Tarefas](docs/Distribuicao_de_Tarefas_SCEA_GR2.pdf): quem entregou cada card, a cronologia por dia e o resumo de cada integrante, gerado a partir do GitHub Project (D17, D32).
- [Funções macro por integrante](docs/FUNCOES_MACRO_FORMULARIO.md): o que cada integrante fez, derivado dos cards que entregou (D17). É o texto do formulário de entrega.
- [Matriz de rastreabilidade](docs/DOC-09-MATRIZ-RASTREABILIDADE.md): cada RF, RNF e RN ligado às classes, ao componente do C4 e ao diagrama de classes.
- [Guia do Sistema](docs/GUIA_DO_SISTEMA.md): o sistema explicado para quem vai programar nele (módulos, camadas, chamada × evento, glossário PT → EN).
- [Dados de demonstração](docs/DADOS_DE_DEMONSTRACAO.md): seed do cenário (perfil `demo`) e o que fica para o cadastro ao vivo.
- [Roteiro da apresentação](docs/ROTEIRO_APRESENTACAO.md): preparação, contas de exemplo por perfil, cadastro ao vivo e ordem da demonstração.

## Como executar o sistema

É o **modo entrega** (GES-09, D23, RNF013): front, back, banco e Mailpit em containers, com o proxy Nginx em HTTPS como única porta de entrada. É o modo da demonstração e o caminho para quem só quer usar o sistema.

### Pré-requisitos

- **Docker** com o Compose v2 (`docker compose version` 2.20 ou superior). No Windows e no macOS, o Docker Desktop já traz os dois.
- **Git**, para clonar os dois repositórios **na mesma pasta**, um ao lado do outro:

```bash
git clone https://github.com/p1lloww/TEDUND1BESMATT1GR2_BACK.git
git clone https://github.com/p1lloww/TEDUND1BESMATT1GR2_FRONT.git
```

Java, Maven, Node e PostgreSQL **não** precisam estar instalados: tudo é compilado e executado dentro dos containers. Se o front estiver em outra pasta, aponte-a em `FRONT_DIR` no `.env`.

### Passo a passo

Na pasta `TEDUND1BESMATT1GR2_BACK`:

```bash
cp .env.example .env                                         # uma vez; preencha as variáveis obrigatórias (tabela abaixo)
docker compose -f docker-compose.yml up -d --build --wait    # o -f é o que escolhe o modo entrega
```

A primeira subida demora alguns minutos, porque compila o back-end e o front. O comando só termina quando os quatro containers estão saudáveis. Depois:

1. Abra **`https://localhost`**. O certificado é autoassinado, então o navegador mostra um aviso uma vez: avance ("Avançado" → "Continuar").
2. Entre com o **administrador inicial**: o e-mail e a senha que você pôs em `SCEA_ADMIN_EMAIL` e `SCEA_ADMIN_PASSWORD`.
3. Os e-mails que o sistema envia (convite do docente e redefinição de senha) ficam na caixa do Mailpit, em **`http://localhost:8025`**.

```bash
docker compose -f docker-compose.yml down       # desliga e mantém os dados
docker compose -f docker-compose.yml down -v    # desliga e apaga o banco (recomeça do zero)
```

Desligue sempre com o mesmo `-f` usado para subir.

```
navegador ──http://localhost──▶ proxy ──▶ 301 para https://localhost
navegador ──https://localhost─▶ proxy (Nginx, TLS)
                                  ├─▶ /        → arquivos do Angular (rota do SPA cai no index.html)
                                  └─▶ /api/**  → back-end, sem o /api ──▶ banco e Mailpit
```

- **Certificado:** criado na primeira subida em `docker/proxy/certs/` (fora do git). Para não ter o aviso, coloque nessa pasta um par do [mkcert](https://github.com/FiloSottile/mkcert) como `scea.crt` e `scea.key`.
- **Portas:** só o proxy publica as do sistema (80 e 443). O back-end e o banco não têm porta: `localhost:8080` e `localhost:5432` recusam a conexão.
- **Swagger:** desligado neste modo (perfil `prod`).
- **Restrições de acesso** (QUA-02; RNF011, RNF012, RNF013): com o sistema no ar, `scripts/verify-access.sh` confere o HTTPS, o CORS, o token e as portas, e sai com erro se algo estiver aberto. Resultados e limites conhecidos em [Verificação das restrições de acesso](docs/VERIFICACAO_ACESSO.md).
- **Fluxo principal e tempos de resposta** (QUA-01; RNF024): com o sistema no ar, `scripts/verify-main-flow.sh` percorre estrutura, espaço, reserva, aprovação e liberação com os três perfis e mede os tempos; precisa de `jq` e grava dados de teste, que inativa no fim. Resultados e limites conhecidos em [Teste ponta a ponta](docs/TESTE_PONTA_A_PONTA.md).
- **Dados do cenário:** `SCEA_PROFILES=prod,demo` no `.env` roda o [seed de demonstração](docs/DADOS_DE_DEMONSTRACAO.md) na subida.
- **Apresentação** (QUA-04, D44): com o seed carregado, `scripts/prepare-demo.sh` cria pela API uma conta de cada perfil, os espaços e solicitações para a análise ao vivo. Preparação, contas e ordem da demonstração em [Roteiro da apresentação](docs/ROTEIRO_APRESENTACAO.md).

### Variáveis do `.env`

O `.env` fica fora do git. As **obrigatórias** não têm valor padrão: sem elas o sistema não sobe.

| Variável | Obrigatória | Padrão | Para que serve |
|---|---|---|---|
| `POSTGRES_DB` | Sim | — | Nome do banco (`scea` no exemplo). |
| `POSTGRES_USER`, `POSTGRES_PASSWORD` | Sim | — | Superusuário do PostgreSQL. Só a imagem do banco usa, na criação; a aplicação nunca. |
| `DB_APP_USER`, `DB_APP_PASSWORD` | Sim | — | Credencial dedicada do back-end, sem superusuário (RNF020). |
| `SCEA_ADMIN_EMAIL`, `SCEA_ADMIN_PASSWORD` | Sim | — | Login e senha do administrador inicial (seção abaixo). |
| `SCEA_JWT_SECRET` | Sim | — | Segredo que assina os tokens de login. Mínimo de 32 bytes; gere com `openssl rand -base64 48`. |
| `SCEA_JWT_EXPIRATION` | Não | `PT1H` | Duração da sessão (ISO-8601). |
| `FRONT_DIR` | Não | `../TEDUND1BESMATT1GR2_FRONT` | Pasta do clone do front, compilado dentro da imagem do proxy. |
| `HTTP_PORT`, `HTTPS_PORT` | Não | `80`, `443` | Portas do proxy nesta máquina. A 80 só redireciona para HTTPS. |
| `SCEA_PUBLIC_URL` | Não | `https://localhost` | Endereço digitado no navegador: origem aceita pelo CORS e base dos links dos e-mails. Com outra `HTTPS_PORT`, inclua a porta. |
| `SCEA_PROFILES` | Não | `prod` | Perfis do Spring no container. `prod,demo` carrega o seed. |
| `MAILPIT_UI_PORT` | Não | `8025` | Porta local da caixa web do Mailpit. |
| `SMTP_*`, `SCEA_MAIL_FROM` | Não | Mailpit | Servidor de e-mail (seção "E-mails"). |

Só no modo desenvolvimento: `SCEA_FRONT_ORIGIN` e `SCEA_FRONT_URL` (padrão `http://localhost:4200`), `DB_HOST`, `DB_PORT` e `MAILPIT_SMTP_PORT`. No modo entrega, o compose define esses valores sozinho.

### Administrador inicial

Só o administrador cadastra docentes, então o primeiro nasce junto com o sistema (D15, D25):

- Na subida, se **não existe nenhum administrador**, o back-end cria a conta com `SCEA_ADMIN_EMAIL` e `SCEA_ADMIN_PASSWORD`. No banco fica só o hash da senha.
- Se já existe um administrador, nada acontece: **mudar as variáveis depois não muda a conta**. Para trocar, recomece com `down -v`.
- Sem as duas variáveis e sem administrador no banco, o back-end para na subida com a mensagem `No administrator account found`.
- É a única conta sem docente vinculado. As demais nascem no cadastro do docente, sem senha, e o docente a define pelo link do convite.

### E-mails (Mailpit)

O back-end envia o convite e a redefinição de senha por SMTP (GES-10, D25, RNF029). O servidor é o **Mailpit** do Docker Compose: ele guarda toda mensagem e **não entrega nada para fora**, então qualquer endereço serve no cadastro.

- **Caixa web:** `http://localhost:8025`, nos dois modos, acessível só desta máquina (D33). É ali que se abre o e-mail e se clica no link.
- **Links:** apontam para `SCEA_PUBLIC_URL` (padrão `https://localhost`). O convite vale 48 horas e a redefinição, 1 hora; cada link funciona uma vez.

| Variável | Padrão | Para que serve |
|---|---|---|
| `SMTP_HOST` | `localhost` | Servidor SMTP. No modo entrega o compose fixa `mailpit`. |
| `SMTP_PORT` | `1025` | Porta do SMTP. No modo entrega o compose fixa `1025`. |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | vazio | Login do SMTP. O Mailpit não pede. |
| `SMTP_AUTH`, `SMTP_STARTTLS` | `false` | Autenticação e STARTTLS, para um servidor real. |
| `SCEA_MAIL_FROM` | `SCEA <nao-responda@scea.local>` | Remetente mostrado nos e-mails. |
| `MAILPIT_UI_PORT` | `8025` | Porta local da caixa web. |
| `MAILPIT_SMTP_PORT` | `1025` | Porta local do SMTP, publicada só no modo desenvolvimento. |

Um servidor SMTP real fica fora do escopo da 1ª unidade: a rede do back-end com o Mailpit não tem saída para a internet (D25).

### Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| `port is already allocated` na 80 ou na 443 | Outra aplicação usa a porta. No `.env`: `HTTP_PORT=8081`, `HTTPS_PORT=8443` e `SCEA_PUBLIC_URL=https://localhost:8443`. |
| O build do proxy falha com `"/package.json": not found` | O clone do front não está em `../TEDUND1BESMATT1GR2_FRONT`. Clone-o ali ou ajuste `FRONT_DIR`. |
| O back-end não fica saudável depois de trocar senhas do `.env` | O banco já foi criado com as senhas antigas. `docker compose -f docker-compose.yml down -v` e suba de novo. |
| O back-end para com `No administrator account found` ou erro do segredo JWT | Falta `SCEA_ADMIN_*` ou `SCEA_JWT_SECRET` (mínimo de 32 bytes) no `.env`. |
| O login do administrador falha | A conta foi criada numa subida anterior, com outra senha. Recomece com `down -v`. |

Para ver o que aconteceu: `docker compose -f docker-compose.yml logs backend`.

## Modo desenvolvimento

Para quem vai programar (D22): só o banco e o Mailpit sobem em containers, e o back-end roda na IDE. Pré-requisitos: JDK 21 ou superior e Docker. Maven não precisa estar instalado (use o wrapper).

```bash
cp .env.example .env     # uma vez; preencha as variáveis obrigatórias
docker compose up -d     # PostgreSQL e Mailpit (os testes usam os dois)
./mvnw verify            # compila e roda os testes
./mvnw spring-boot:run   # sobe a aplicação em http://localhost:8080
```

No Windows, use `mvnw.cmd` no lugar de `./mvnw`. Pela IDE, rode a classe `br.edu.ucsal.as.scea.SceaApplication`.

- **Sem o `-f`**, o `docker compose up` mescla o `docker-compose.override.yml`: o proxy e o back-end ficam desligados, e o banco e o SMTP do Mailpit ganham portas em `127.0.0.1` (5432 e 1025). Desligue com `docker compose down`, também sem o `-f`.
- **O banco com porta local existe só neste modo** e nunca é o da demonstração (D22, RNF012). A porta escuta só na própria máquina.
- **Swagger:** `http://localhost:8080/swagger-ui.html`.
- **Front:** `npm start` no [repositório do front](https://github.com/p1lloww/TEDUND1BESMATT1GR2_FRONT), em `http://localhost:4200`. Os links dos e-mails apontam para esse endereço.
- **Seed do cenário:** `SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run`.

## Mapa do código

O back-end é um **monolito modular** (D16): uma única aplicação dividida em módulos com fronteiras claras, para que cada um possa virar um microsserviço na 2ª unidade.

```
src/main/java/br/edu/ucsal/as/scea/
├── SceaApplication.java
├── academic/      Estrutura Acadêmica: IES, Pró-reitoria, CA, Curso, Docente
├── identity/      Identidade e Acesso: conta, perfis, autenticação
├── spaces/        Espaços: espaços, laboratórios, computadores, softwares instalados
├── requests/      Solicitações: reservas, solicitações de software, disponibilidade
├── audit/         Auditoria: escuta os eventos e guarda os logs
└── shared/        Contratos usados por todos (sem regra de negócio)
    └── audit/     AuditEvent e OperationType (RF021)
```

Cada módulo de negócio tem as mesmas camadas (RNF027):

| Pacote | Conteúdo | Visível para outros módulos? |
|---|---|---|
| `api` | Interfaces e DTOs (records) da API pública do módulo | **Sim**, é a única porta de entrada |
| `controller` | Endpoints REST | Não |
| `service` | Regras de negócio, validações e implementações da `api` | Não |
| `persistence` | Entidades JPA e repositórios | Não |

Dependências permitidas entre módulos:

```
academic ──▶ identity    criar e atualizar a conta do docente (D15)
requests ──▶ spaces      consultar o espaço
requests ──▶ academic    dados do solicitante e IES do CA (D26)
spaces   ──▶ academic    CA ativo e IES do CA (RN015, D26)
todos    ──▶ shared      contrato do evento de auditoria
```

Qualquer outra dependência entre módulos (e qualquer ciclo) é proibida. O `ModuleBoundariesTest` (QUA-03, ArchUnit) confere esta lista, o acesso só pelo pacote `api` e a ausência de ciclos: ao mudar a lista, mude o teste junto. Para avisar que algo aconteceu sem depender de outro módulo, publique um evento. A auditoria funciona assim. Detalhes nas seções 3 a 8 do [Guia do Sistema](docs/GUIA_DO_SISTEMA.md).

## Padrões de código

- **Código em inglês** (D20): pacotes, classes, métodos, Javadoc, tabelas e colunas. Mensagens ao usuário, `docs/` e issues em português. Use o glossário do guia para traduzir os termos.
- **IDs em `UUID`** (D21), gerados pela aplicação.
- **Injeção pelo construtor**, com campos `final` e sem `@Autowired` (com um único construtor, o Spring injeta sozinho).
- **Implementações da `api` sem `public`**: a classe `XxxApiImpl` fica no `service` como package-private. Outros módulos só enxergam a interface.
- **DTOs como `record`**, com entrada e saída separadas (ex.: `CreateAccountCommand` → `CreatedAccount`).
- **Regra de negócio e validação só no back-end** (RNF022), na camada `service`.
- **Envio de e-mail** (GES-10): use `EmailSender.send(new EmailMessage(para, assunto, corpo))`, de `shared.mail`, sempre **depois do commit**. O método nunca lança exceção: devolve `false` se o SMTP falhar (fica no log, sem o corpo), e quem chamou decide o aviso (D25).
- **Log de auditoria imutável** (AUD-02, D08, RNF016): nenhuma rota altera ou exclui log; o `AuditLogRepository` só tem `save` e leituras, e o `AuditLog` é `@Immutable`. No banco, o usuário do back não tem `UPDATE`, `DELETE` nem `TRUNCATE` em `audit_log`, e gatilhos recusam os três para qualquer usuário. O `AuditLogImmutabilityTest` quebra o build se aparecer uma rota de escrita no módulo de auditoria.
- **Consulta de auditoria** (AUD-03, RF022): `GET /audit-logs`, só Administrador, paginada do mais recente para o mais antigo. Filtros opcionais, que se somam: período `from`/`to` (datas inclusivas, no fuso da instituição), `accountId` (usuário), `operationType` e `entityType` (sem diferenciar maiúsculas), mais `entityId` para o histórico de um registro. `GET /audit-logs/entity-types` lista as entidades que já têm log, para o filtro da tela. O período com fim antes do início recebe 422.
- **Dados sensíveis fora dos logs**: senhas e hashes nunca aparecem em `toString`, logs ou eventos de auditoria (RNF009, RN026).
- **Autorização** (IDA-03, RNF010): toda rota exige token, exceto o login e a definição de senha pelo link do e-mail (`POST /auth/password`). Cada controller declara o perfil com `@PreAuthorize(AccessProfiles.ADMIN | COLLABORATOR | USER)`, na classe ou em cada método; o `ControllerAuthorizationTest` falha se uma rota nova ficar sem perfil. O CORS aceita só a origem do front (`SCEA_FRONT_ORIGIN`, padrão `http://localhost:4200`).
- **Sessão e logout** (IDA-04, RF003, RNF014): o token expira em `SCEA_JWT_EXPIRATION` (padrão 1 hora). Cada conta tem uma versão de token (`token_version`), gravada no token na claim `ver`; a cada requisição o `TokenVersionValidator` confere se a conta existe, está ativa e ainda tem essa versão. `POST /auth/logout` soma 1 à versão e revoga todos os tokens já emitidos da conta (o mesmo acontece ao revogar um perfil). Token expirado, revogado ou de conta inativada recebe 401.
- **Conta do docente na tela do admin** (EST-11, RF019, D25): o `ProfessorResponse` traz o `accountId`, obtido pela `AccountsApi` (uma consulta por página da listagem). `GET /accounts/{id}` (só Administrador) devolve login, se a conta está ativa, os perfis e `passwordDefined`: `false` enquanto o convite está pendente (a tela oferece "Reenviar convite"), `true` depois que a senha foi definida ("Enviar link de redefinição"). Nada de hash, token ou versão do token (RNF009).
- **Solicitação de reserva** (SOL-02, RF039, RN016 a RN018, RN030): `POST /reservations`, perfil Usuário. O corpo traz só o espaço, a data de uso e as horas; o solicitante, o nome, o CA e a data da solicitação vêm da conta do token pela `AcademicApi` (D06). O espaço deve existir, estar ativo e ser da mesma IES do CA do docente (D26); conta sem docente ativo não solicita. Hora final > hora inicial e data de uso >= hoje são regras da entidade `Reservation` (D24), repetidas por `CHECK` no banco. A reserva nasce Pendente.
- **Confirmar liberação** (SOL-07, RF043, RN020, RN023): `PATCH /reservations/{id}/release`, perfil Usuário. Só o autor de uma reserva **Aprovada**; ela vira **Finalizada** (`releasedAt`) e deixa de contar na disponibilidade, porque a aprovação só compara com reservas Aprovadas (D01): o resto do período pode ser aprovado para outro pedido. A linha é travada como na aprovação; o evento vai para a auditoria.
- **Reprovar solicitação** (SOL-06, RF032, RF035, RN021): `PATCH /reservations/{id}/reject` e `PATCH /software-requests/{id}/reject`, perfil Colaborador, corpo `{"justification": "..."}` (obrigatória, até 500 caracteres; sem ela → 400). Só Pendente e só do CA do colaborador (RN015); vale também para espaço inativado depois do pedido. A justificativa aparece para o solicitante em `GET /my-requests` e vai para a auditoria (REJECT).
- **Inativar espaço** (ESP-05, RF029, RNF004, D10, D18, D38): `PATCH /spaces/{id}/deactivate` com `{"reason", "confirmed"}`, perfil Colaborador, só espaço do próprio CA (RN015). Sem `confirmed: true` nada muda: a resposta traz `deactivated: false` e `affectedReservations`, as reservas **Aprovadas** com data de uso de hoje em diante (data, horário e nome do solicitante). Com `confirmed: true` o espaço é inativado e as reservas continuam aprovadas. As reservas vêm de Solicitações pela porta `SpaceReservationsQuery`, definida em `spaces.api` e implementada em `requests` (D18): Espaços não depende de Solicitações. Em `GET /spaces` o `centerId` é opcional e em `POST /spaces` o `academicCenterId` também: ausentes, vale o CA do colaborador do token.
- **Aprovar reserva** (SOL-05, RF031, RN018 a RN020, RNF025, D01, D02, D36): `PATCH /reservations/{id}/approve`, perfil Colaborador, só para espaços ativos do CA do colaborador (RN015). Aprova só se nenhuma reserva **Aprovada** do mesmo espaço e data se sobrepõe; o intervalo é fechado no início e aberto no fim (`Reservation.overlaps`: 07:00–09:30 e 09:30–11:00 não conflitam). Sobreposição → 409 com o horário em conflito. Concorrência: a linha da solicitação é travada (`SELECT ... FOR UPDATE`) e o par espaço e data também, com `pg_advisory_xact_lock` (liberado no commit): uma segunda aprovação do mesmo espaço e data espera a primeira e então a enxerga. O `ReservationApprovalConcurrencyTest` prova isso no PostgreSQL. A aprovação vai para a auditoria (APPROVE). Editar e cancelar leem a solicitação com a mesma trava de linha: se o docente cancela ou edita no instante da aprovação, espera, vê "Aprovada" e recebe 422 (D36).
- **Consultar espaços** (ESP-06, RF038, RN020, RN030, D01, D18, D26, D39): `GET /spaces/catalog?from=2026-10-13&to=2026-10-13`, perfil Usuário. Lista os espaços **ativos** da IES do CA do docente da conta, pela sigla, com tipo, capacidade e localização. Laboratório de informática vem com `computerLab: true`, `computerTypeName` e `softwares`; o `id` do espaço é o `computerLabId` de `POST /software-requests`. `reservedPeriods` traz as reservas **Aprovadas** de `from` a `to` (data e horário, sem o solicitante): sem `from` vale hoje, sem `to` não há limite. Os períodos vêm de Solicitações pela porta `SpaceReservationsQuery` (D18). Conta sem docente ativo recebe 422.
- **Consultar disponibilidade** (SOL-08, RF038, RN020, RN030, D01, D26): `GET /reservations/availability?spaceId=...&date=2026-10-13&startTime=09:00&endTime=10:00`, perfil Usuário. Retorna `available: true|false` para um espaço ativo da mesma IES do docente. Somente reservas **Aprovadas** bloqueiam o período, usando a mesma regra `Reservation.overlaps` da aprovação; períodos apenas encostados continuam disponíveis e reservas Finalizadas deixam de bloquear automaticamente.
- **Listas de solicitações** (SOL-04, RF030, RF042, RN015): `GET /reservations/pending` (Colaborador, paginada, da data de uso mais próxima) traz as reservas Pendentes dos espaços do CA do colaborador, inclusive espaços inativados depois; o CA vem da conta do token e os espaços pela `SpacesApi.findSpaceIdsOfCenter`. `GET /my-requests` (Usuário) traz as solicitações de espaço e de software do próprio usuário, da mais recente para a mais antiga, com status e justificativa. Os nomes dos solicitantes vêm de uma só chamada à `AcademicApi.findProfessors`.
- **Relatórios do administrador** (EST-09, RF023, RF024, RN010, RNF006, D08, D16, D41): `GET /academic-reports/structure` traz todas as IES (com o reitor e as pró-reitorias), os CAs de cada IES (com o coordenador) e os cursos de cada CA (com os turnos e o coordenador). `GET /academic-reports/professors` traz os docentes, cada um no seu CA, e o CA na sua IES. Os dois são do perfil Administrador, não têm filtro, incluem registros ativos e inativos com o `status` e mostram só quem ocupa cada cargo hoje. Toda resposta traz `issuedBy` (conta, e-mail de login e, se o administrador for docente, o nome) e `issuedAt`. Os equivalentes `/academic-reports/structure.pdf` e `/academic-reports/professors.pdf` exportam o mesmo conteúdo em PDF, com "Emitido por" e "Emitido em" no topo. O desenho do PDF é comum aos relatórios dos dois módulos: `PdfTextWriter`, em `shared.pdf`.
- **Relatórios do colaborador e do usuário** (SOL-12, RF037, RF047, RNF006, D08, D16, D40): `GET /request-reports/collaborator` (Colaborador) traz todos os dados dos espaços do próprio CA e as solicitações aprovadas, reprovadas, finalizadas ou instaladas, com justificativas, cuja data da solicitação esteja entre `from` e `to`. `GET /request-reports/user` (Usuário) traz no mesmo período somente as reservas e solicitações de software do docente da conta, com status e justificativas. Os equivalentes `/request-reports/collaborator.pdf` e `/request-reports/user.pdf` exportam o mesmo conteúdo em PDF. Solicitações consulta os dados dos espaços somente pela API pública `SpacesApi`.
- **Editar e cancelar reserva** (SOL-03, RF040, RF041, RN022): `PUT /reservations/{id}` e `PATCH /reservations/{id}/cancel`, perfil Usuário. Só o autor (o docente da conta do token) e só enquanto Pendente; as duas restrições são regras da entidade `Reservation` (D24). A edição revalida o RN017 (data de uso a partir do dia da edição, D35) e o espaço (existe, ativo, mesma IES: RN018, RN030). Cancelar não apaga: a solicitação fica Cancelada (D07, D11). As duas operações vão para a auditoria.
- **Solicitação de software** (SOL-09, RF044 a RF046, RN014, RN022, RN025, RN030): `POST /software-requests`, `GET /software-requests/{id}`, `PUT /software-requests/{id}` e `PATCH /software-requests/{id}/cancel`, perfil Usuário. O `GET` devolve a solicitação com os itens só ao autor, em qualquer status (a tela de edição carrega os itens por ele); a de outro autor responde 404. A solicitação é independente de reserva (D03), aceita um ou mais softwares com URL, tipo de licença e objetivo e somente pode apontar para laboratório de informática ativo da mesma IES. O solicitante vem da conta autenticada; apenas o autor edita ou cancela enquanto o status está Pendente.
- **Análise e instalação de software** (SOL-10, RF033, RF034, RF036, RN015, RN024, D03): `GET /software-requests/pending`, perfil Colaborador, lista de forma paginada somente as solicitações Pendentes dos laboratórios do CA da conta autenticada; `GET /software-requests/approved` (SOL-14) lista do mesmo jeito as Aprovadas, que aguardam o registro da instalação. `PATCH /software-requests/{id}/approve` faz `PENDING → APPROVED`; `PATCH /software-requests/{id}/install` aceita somente uma solicitação Aprovada, faz `APPROVED → INSTALLED` e envia cada item à `SpacesApi.registerInstalledSoftware`, que o inclui no inventário do laboratório. A linha da solicitação é travada durante as transições, e aprovação, instalação e inclusões no inventário são auditadas.
- **Convite e definição de senha** (IDA-07, D25, RN026): o cadastro do docente cria a conta sem senha pela `AccountsApi`, na mesma transação, e o `PasswordTokenService` gera o token do convite (aleatório, 48 h, uso único). No banco fica só o SHA-256 do token. Depois do commit, o `PasswordLinkMailer` envia o link `SCEA_FRONT_URL/set-password?token=...` (padrão `http://localhost:4200`); a falha no envio não desfaz o cadastro e fica na auditoria. A resposta do `POST /professors` e a do `POST /accounts/{id}/password-link` trazem `emailSent` (`true` se o servidor de e-mail aceitou a mensagem), para o administrador saber se precisa reenviar (IDA-11, RN029). O docente define a senha em `POST /auth/password` (8 a 72 caracteres, D31). Um link novo, a troca de e-mail e a inativação revogam os links pendentes.
- **Padrão de API** (GES-06): DTOs com Bean Validation, erros no formato `ApiError` com mensagens em português, sanitização automática e Swagger em `/swagger-ui.html`. Detalhes em [docs/PADRAO_API.md](docs/PADRAO_API.md).
- **Cite os requisitos e as decisões** no Javadoc quando a regra vier deles (ex.: `(RF015, D15)`).

## Fluxo de trabalho

- Tarefas no GitHub Project **SCEA - TED GR2**. Título das issues: `[CÓD] título`.
- A `main` é protegida: crie uma branch (`feat/CÓD-descricao`, `fix/...`, `docs/...`), abra um PR com `Closes #N` e peça 1 aprovação.
- Rode `./mvnw verify` antes de abrir o PR.

## Pipeline (CI)

Todo PR, e todo push na `main`, roda o workflow [CI](.github/workflows/ci.yml) no GitHub Actions:

```
PR aberto ou atualizado
   │
   ▼
sobe o PostgreSQL e o Mailpit (mesmo docker-compose do desenvolvimento local)
   │
   ▼
./mvnw verify ──▶ compila ──▶ roda todos os testes (inclusive os que usam o banco real)
   │
   ▼
JaCoCo ──▶ tabela de cobertura por módulo ──▶ comentário no PR + resumo da execução
```

Como ler o resultado no PR:

- **Check "CI / Build e testes"** no fim do PR: verde significa que compilou e todos os testes passaram. Vermelho bloqueia o merge, porque o check é obrigatório na `main`.
- **Se ficou vermelho**, clique em *Details* e abra o passo que falhou. "Build e testes" mostra o erro de compilação ou o teste que quebrou (procure `FAIL` ou `ERROR`). Os relatórios dos testes ficam no artifact `relatorio-testes`, no resumo da execução, e os logs do banco no passo "Logs do PostgreSQL".
- **Comentário "Cobertura de testes (JaCoCo)"**: o bot cria um único comentário e o atualiza a cada push. A coluna *Linhas* mostra quanto do código os testes executam; *Desvios* mostra quantos caminhos de `if`/`switch` foram percorridos. Não há meta mínima. O revisor acompanha principalmente a linha **Solicitações** (regras de sobreposição e aprovação, SOL-11) e se a cobertura do módulo alterado caiu.
- **Relatório completo**, classe a classe e linha a linha: baixe o artifact `relatorio-cobertura` no resumo da execução e abra o `index.html`. Localmente, ele fica em `target/site/jacoco/index.html` depois do `./mvnw verify`.
