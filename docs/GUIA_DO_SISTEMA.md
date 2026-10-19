# Guia do Sistema — SCEA

Explicação do SCEA para quem vai programar nele: o que o sistema faz, como o back-end está organizado e por quê. Não substitui o [Documento de Requisitos](Documento_de_Requisitos_SCEA_v1_2.md) nem as [Decisões](DECISOES.md), que continuam sendo a fonte da verdade; este guia ajuda a entendê-los.

---

## 1. O sistema contado pelo cliente

> Somos uma universidade (a UCSal). Temos vários **Centros Acadêmicos** (CAs), que são as nossas escolas: Engenharias (CCET), Educação (CEDU) e outras. Cada CA tem seus **cursos** e seus **professores**.
>
> Cada CA também tem seus **espaços**: salas, laboratórios e auditórios. Hoje o professor pede o laboratório por WhatsApp, o coordenador anota num caderno, dois professores aparecem no mesmo laboratório ao mesmo tempo e o software da aula às vezes não está instalado.
>
> Queremos um sistema em que o **professor peça o espaço** e o **coordenador do CA aprove ou recuse**.

**Um dia no sistema:**

1. A Prof.ª Ana, do CCET, pede o **Laboratório 3 para 13/03, das 07:00 às 09:30**. Um pedido é para um espaço só.
2. O pedido fica **pendente**. O coordenador do CCET **aprova** (se recusar, precisa justificar).
3. O laboratório fica **bloqueado naquele dia e horário**. Outro pedido que se sobreponha a esse horário, mesmo parcialmente, não pode ser aprovado (D02).
4. A aula acaba às 09:00. A Ana **confirma a liberação** no sistema e o horário volta a ficar livre (D01).

Para software é parecido: a Ana pede a instalação do Python no Lab 3 (link, tipo de licença, objetivo), o coordenador aprova, a equipe instala e o software entra na lista do laboratório (D03).

**O que mais o cliente quer:**

- **Nada é apagado**: CA fechado, professor afastado ou laboratório em reforma ficam **inativos**, e cadastro inativo não recebe novos vínculos (D07).
- **Tudo é auditado**: quem fez o quê, quando e o que mudou (RF021, D08).
- **Relatórios** para o administrador, para o coordenador e para o professor.

## 2. Quem usa o sistema, e por que o docente tem login

| Perfil | Quem é | O que faz |
|---|---|---|
| **Administrador** | TI ou secretaria geral | Cadastra IES, CAs, cursos e docentes; atribui perfis; consulta a auditoria; emite os relatórios gerais |
| **Colaborador** | Docente **coordenador de CA** | Cadastra os espaços do seu CA; aprova ou reprova as solicitações; emite os relatórios do CA |
| **Usuário** | **Todo docente** ativo | Pede espaços e softwares; acompanha os pedidos; confirma a liberação; emite os seus relatórios |

Os perfis se acumulam: o coordenador tem **Usuário + Colaborador** (D04).

**Quem usa o sistema no dia a dia são os próprios docentes.** Para pedir um espaço, o docente precisa entrar no sistema, ou seja, precisa de login e senha. Como não existe autocadastro (não pode qualquer pessoa se cadastrar como professor), a conta nasce quando o administrador cadastra o docente. Pela **D25** (que substituiu a senha temporária da D15), a conta nasce **sem senha** e o docente recebe por e-mail um **convite** com um link para definir a própria senha. Ninguém além dele conhece a senha, nem o administrador. O login é o e-mail do docente (D15), e o mesmo mecanismo de link serve para o "esqueci minha senha".

**Docente e Usuário são coisas diferentes, de propósito:**

- **Docente** (`Professor`) é a **pessoa**: matrícula, nome, e-mail, CA. Fica no módulo Estrutura Acadêmica.
- **Usuário** (`UserAccount`) é a **conta de acesso**: login, hash da senha, perfis. Fica no módulo Identidade e Acesso e se liga ao docente **pelo id**. O admin inicial é um Usuário sem Docente.

Analogia: o **RH** registra o funcionário; a **portaria** faz o crachá. A portaria não guarda a ficha do RH, só o número do funcionário.

## 3. Objetivos da arquitetura

Os objetivos da arquitetura são os **atributos de qualidade** que o SCEA precisa atingir. Eles orientam as decisões estruturais e servem de critério para escolher entre alternativas: diante de duas soluções, fica a que atende melhor a esses objetivos. As funções do sistema (os RF) podem ser entregues por quase qualquer arquitetura; o que levou a esta são as qualidades abaixo.

Três conceitos que não se confundem:

| | O que é | Quem define | Exemplo no SCEA |
|---|---|---|---|
| **Objetivo** | Qualidade que o sistema precisa ter | Vem dos requisitos e do contexto | Poder ser quebrado em microsserviços na 2ª unidade |
| **Restrição** | Limite imposto de fora, que não se discute | Professor ou cliente | Front em Angular, back em Java/Spring, banco PostgreSQL (RNF018–RNF023) |
| **Decisão** | Escolha da equipe entre alternativas, para atingir um objetivo dentro das restrições | Equipe, registrada em [DECISOES.md](DECISOES.md) | Monolito modular com módulos donos dos seus dados (D16) |

Nem todo requisito não funcional é um objetivo da arquitetura. Os de tecnologia (RNF018–RNF023) são restrições, e os de apresentação (por exemplo, datas em dd/mm/aaaa, RNF005) são requisitos de tela que não mudam a estrutura do sistema.

### 3.1 Manutenibilidade e evolução

- **Por quê:** na 2ª unidade cada módulo deve poder virar um microsserviço (D16). Quatro devs trabalham em paralelo, e cada um precisa mexer num módulo sem quebrar os outros.
- **Decisões:** monolito modular, com cada módulo dono dos seus dados e acessível só pela sua `api/` (D16, seções 4 a 7). Camadas controle, serviço e persistência (RNF027). Dependência invertida quando um módulo precisa de quem depende dele: `spaces` declara `SpaceReservationsQuery` e `requests` implementa. Migrations separadas por módulo.
- **Como verificar:** o `ModuleBoundariesTest` (ArchUnit, QUA-03) falha o build se um módulo importar o interior de outro ou se surgir um ciclo. O pipeline (QUA-07) roda os testes em todo PR.

**Camadas, e não Clean Architecture, dentro do módulo (D45).** Monolito modular e Clean Architecture respondem a perguntas diferentes e podem andar juntos:

| | Monolito modular | Clean Architecture |
|---|---|---|
| Pergunta | Como dividir o sistema em pedaços de negócio? | Como organizar o interior de cada pedaço? |
| Corte | Vertical: Espaços, Solicitações, Identidade... | Em anéis: domínio, casos de uso, adaptadores |
| Regra | Um módulo só usa outro pela `api/` | Dentro do módulo, as dependências apontam para o domínio, que não conhece framework nem banco |

O SCEA adota a primeira e, dentro de cada módulo, as **camadas** do RNF027 (controle → serviço → persistência). Por isso as entidades são **entidades JPA**: a mesma classe guarda a regra de negócio e o mapeamento para a tabela. Em `Space`, por exemplo, `deactivate(reason)` (RF029) convive com `@Entity`, `@Table` e `@Column`. Na Clean Architecture seriam duas classes, um `Space` de domínio sem anotações e uma entidade JPA na borda, ligadas por um mapeador.

Motivos:

- O objetivo é a separação **entre** módulos, para a quebra em microsserviços. O `ModuleBoundariesTest` já garante essa separação, e a Clean Architecture não a reforça.
- Isolar o domínio do Spring e do PostgreSQL não é objetivo: os dois são restrições do projeto (RNF019, RNF020) e não vão ser trocados.
- O custo: cada entidade viraria duas classes e um mapeador, e cada repositório, uma interface no domínio e uma implementação na borda. Isso dobra o código de persistência de uma equipe de quatro com prazo curto.
- A regra continua testável sem banco, porque fica na entidade: `SpaceTest` testa `deactivate` sem subir o Spring.

A inversão de dependência continua sendo usada onde ela resolve um problema real, **entre módulos** (o `SpaceReservationsQuery` acima).

### 3.2 Segurança

- **Por quê:** é o maior grupo de não funcionais (RNF007–RNF017). O sistema guarda dados pessoais de docentes (LGPD, RNF017), e aprovar ou reprovar um pedido é uma ação que só o perfil certo pode fazer.
- **Decisões:**
  - **Controle de acesso:** Spring Security com JWT, senha com BCrypt e perfis no PostgreSQL (RNF007–RNF009). Perfil exigido em cada endpoint com `@PreAuthorize`, independentemente do que o front mostra (RNF010). Token expira em 1 hora (RNF014).
  - **Isolamento:** o back só aceita a origem do front (CORS) e requisições com token (RNF011). O banco fica numa rede interna, sem porta publicada, e o back usa uma credencial dedicada (RNF012). Tudo passa pelo proxy Nginx com HTTPS (RNF013, D23).
  - **Proteção das entradas:** validação e sanitização no back e consultas parametrizadas (RNF015).
  - **Rastreabilidade:** toda operação gera um log de auditoria, que a aplicação não consegue alterar nem apagar; a migration retira `UPDATE`, `DELETE` e `TRUNCATE` da tabela (RNF016).
- **Como verificar:** `ControllerAuthorizationTest` falha se uma rota nova ficar sem perfil; `scripts/verify-access.sh` (QUA-02) confere HTTPS, CORS, token e portas com o sistema no ar; `AuditLogImmutabilityTest` confere que o módulo de auditoria não tem rota de escrita, que o repositório só insere e lê e que o log não tem setter.

### 3.3 Integridade e consistência dos dados

- **Por quê:** o valor do sistema está em não haver duas reservas aprovadas para o mesmo espaço no mesmo horário (RN019). Um erro aqui leva dois professores ao mesmo laboratório, que é exatamente o problema que o cliente quer resolver.
- **Decisões:** toda regra de negócio fica no back (RNF022). A aprovação roda numa transação com duas travas: a da solicitação (`SELECT ... FOR UPDATE`) e a do par espaço e data (`pg_advisory_xact_lock`) (RNF025, D36). Chaves estrangeiras e restrições no banco (RNF026). Nada é apagado: cadastros são inativados (D07), e a inativação não age em cascata (D28).
- **Como verificar:** `ReservationApprovalConcurrencyTest` dispara duas aprovações simultâneas de pedidos que se sobrepõem: a segunda espera a primeira e é recusada. Editar ou cancelar durante a aprovação também espera e é recusado; `ReservationOverlapIntegrationTest` cobre as sobreposições parciais.

### 3.4 Desempenho

- **Por quê:** consultas e cadastros devem responder em até 3 segundos em 95% das requisições, em condições normais de uso (RNF024).
- **Decisões:** "condições normais" é um usuário por vez no modo entrega, sem teste de carga (D42). Consultas paginadas e buscas por índice (por exemplo, `lower(login)`).
- **Como verificar:** `scripts/verify-main-flow.sh` (QUA-01) mede 30 amostras de cada consulta e reprova se o percentil 95 passar do limite. Resultado em [Teste ponta a ponta](TESTE_PONTA_A_PONTA.md).

### 3.5 O que ficou de fora de propósito

**Disponibilidade e escalabilidade** não são objetivos desta entrega. Nenhum requisito pede, e o uso esperado é pequeno e sem picos: poucas instituições e poucos usuários ao mesmo tempo. Por isso o sistema roda numa instância só, no Docker Compose, sem redundância. Se virar requisito, a separação em módulos (3.1) é o que permite escalar só a parte que precisar.

## 4. Os módulos (D16)

O back-end é um **monolito modular**: uma única aplicação, dividida em módulos com fronteiras claras, para que na 2ª unidade cada módulo possa virar um microsserviço. Cada módulo é **dono** dos seus dados: só ele grava e altera esses dados; os outros pedem pela API pública.

| Módulo | Pacote | Pergunta que responde | É dono de | Quem usa |
|---|---|---|---|---|
| Estrutura Acadêmica | `academic` | Quem é quem na universidade? | IES, Pró-reitoria, CA, Curso, **Docente** | Administrador |
| Identidade e Acesso | `identity` | Quem pode entrar e fazer o quê? | Usuário (conta), Perfil, autenticação | Todos (login, definir e redefinir a senha); Administrador (perfis, reenvio de convite) |
| Espaços | `spaces` | Que lugares existem? | Espaço, laboratório, computadores, softwares instalados | Colaborador |
| Solicitações | `requests` | Quem pediu o quê, e foi aprovado? | Reservas, solicitações de software, disponibilidade (D01) | Usuário (pede), Colaborador (analisa) |
| Auditoria | `audit` | O que aconteceu, quando e por quem? | Logs de auditoria | Administrador (consulta) |
| — | `shared` | — | Contratos usados por todos (ex.: evento de auditoria) | Todos os módulos |

Pontos que costumam confundir:

- **Espaços** diz o que existe e se o espaço está ativo. **Se ele está livre na terça às 8h** é responsabilidade de **Solicitações**, calculada a partir das reservas aprovadas (D01).
- **Relatórios** ficam no módulo dono dos dados: os do administrador em `academic`, os do colaborador e do usuário em `requests`.
- O **`shared`** não é um módulo de negócio. Não depende de nenhum módulo e não tem regra de negócio.

## 5. Dependências entre módulos

Uma seta de **ator → módulo** quer dizer "usa pela tela". Uma seta de **módulo → módulo** quer dizer "o código importa classes do outro". Só estas dependências de código são permitidas:

```
academic ──▶ identity    criar e atualizar a conta do docente (D15)
requests ──▶ spaces      consultar o espaço (existe? está ativo? é laboratório? de qual CA?)
requests ──▶ academic    dados do solicitante e IES do CA (D26)
spaces   ──▶ academic    CA ativo e IES do CA (RN015, D26)
todos    ──▶ shared      contrato do evento de auditoria
audit    ──▶ shared      escuta os eventos; ninguém depende de audit
```

**Sem ciclos.** Se A depende de B e B depende de A, os dois são, na prática, um módulo só: não dá para testar, alterar ou separar um sem o outro, e na 2ª unidade um microsserviço não subiria sem o outro.

Quando um módulo precisa de algo de quem depende dele, a dependência é **invertida**. Exemplo da D18: `spaces` precisa saber se um espaço tem reservas futuras, mas quem tem as reservas é `requests`. Então `spaces` define uma interface na sua `api`, e `requests` a implementa. A seta continua indo só de `requests` para `spaces`.

O card QUA-03 transforma essas regras em teste automatizado.

## 6. As camadas de um módulo (RNF027)

Todo módulo tem a mesma estrutura:

```
br.edu.ucsal.as.scea.<módulo>
├── api/          a "vitrine": interfaces e DTOs que OUTROS MÓDULOS podem usar
├── controller/   endpoints REST: a porta de entrada HTTP, que o Angular chama
├── service/      regras de negócio, validações (RNF022) e implementações da api
└── persistence/  entidades e repositórios (tabelas)
```

**Existem duas "APIs" diferentes:**

| | Quem usa | Como | Onde |
|---|---|---|---|
| API REST | o front-end (Angular) | requisição HTTP com JSON | `controller/` |
| API pública do módulo | outros módulos do back | chamada de método Java | `api/` |

O Angular **não chama uma classe**: ele manda `POST /professors` e o Spring entrega a requisição ao método do controller anotado com esse caminho.

**Regra de ouro:** de fora de um módulo, só se importa o pacote `api` dele. `controller`, `service` e `persistence` são internos.

## 7. Interface na `api`, implementação no `service`

A API pública de um módulo é uma **interface**: ela diz *o que* o módulo oferece, sem mostrar *como* faz. A implementação fica escondida no `service`.

```java
// identity/api/AccountsApi.java — o contrato (vitrine)
public interface AccountsApi {
    CreatedAccount createForProfessor(CreateAccountCommand command);
}

// identity/service/AccountsApiImpl.java — a implementação (interna)
@Service
class AccountsApiImpl implements AccountsApi {
    // grava a UserAccount sem senha, gera o token do convite e agenda o e-mail...
}

// academic/service/ProfessorService.java — quem usa
@Service
public class ProfessorService {
    private final AccountsApi accountsApi;   // só conhece a interface
    // o Spring injeta a AccountsApiImpl sem que academic saiba que ela existe
}
```

Por que não chamar a classe concreta direto:

1. **Esconde o interno:** `academic` não consegue mexer no repositório de contas nem na tabela de usuários, porque não enxerga nada disso.
2. **Troca sem impacto:** na 2ª unidade, `identity` vira microsserviço. Basta criar outra implementação de `AccountsApi` que chama o serviço por HTTP; o `ProfessorService` não muda uma linha.
3. **Teste isolado:** para testar `ProfessorService`, dá para usar uma `AccountsApi` falsa, sem banco e sem `identity`.

**O mínimo necessário cruza a fronteira.** `createForProfessor` recebe só o **id do docente** (a ligação, D15) e o **e-mail** (vira o login e recebe o convite). O nome não entra (é dado da Estrutura, e a Identidade não precisa dele), nem o perfil (todo docente começa como Usuário, D04). Volta só o **id da conta**: a senha nunca sai do módulo Identidade (D25).

## 8. Chamada direta × evento

| Situação | Mecanismo | Exemplo no SCEA |
|---|---|---|
| Preciso da resposta, ou o outro pode **vetar** a operação | **chamada pela API pública** (síncrona, mesma transação) | criar conta; trocar o login quando o e-mail do docente muda (se o e-mail já for de outra conta, a edição inteira é recusada) |
| Só quero **avisar** que algo aconteceu | **evento** | auditoria; envio do e-mail de convite depois do commit (D25) |

**Evento** é um aviso no mural: o módulo publica "aconteceu X" e quem tiver interesse escuta. Quem publica não sabe quem escuta e não espera resposta. No monolito, o "mural" é o próprio Spring (`ApplicationEventPublisher` para publicar e `@EventListener` para escutar), tudo em memória. Fila e broker (RabbitMQ, Kafka) só entram quando os módulos forem processos separados.

**Por que a auditoria usa eventos:** o RF021 manda auditar operações de todos os módulos. Se cada um chamasse a Auditoria direto, todos dependeriam dela. Com eventos, cada módulo só publica um `AuditEvent` (contrato no `shared`), e a Auditoria escuta e grava.

**Ganho extra:** para acrescentar um comportamento novo (por exemplo, mandar e-mail quando a conta é criada), basta criar um novo ouvinte do evento, **sem alterar** o módulo que publica (princípio Aberto/Fechado).

## 9. Fluxo completo: cadastro de docente

```
1. Admin preenche "Novo docente" no Angular
2. Angular ──POST /professors (JSON)──▶ academic.controller.ProfessorController
3. ProfessorService valida e grava o Professor                → id 42
4. ProfessorService chama accountsApi.createAccount(42, "ana@ucsal.br")
5. identity cria a UserAccount: login = e-mail, perfil Usuário, sem senha,
   e grava o hash de um token de convite (48 h, uso único)
6. academic publica um AuditEvent (inclusão de docente)
7. Commit da transação
8. identity envia o e-mail "Defina sua senha: https://.../set-password?token=..."
9. Resposta ao Angular: docente cadastrado, convite enviado
10. Ana abre o link → Angular → POST /auth/password (token + nova senha)
    → identity confere o token (existe? expirou? já usado?), grava o BCrypt
      e invalida o token
```

Os passos 3 a 6 acontecem **na mesma transação**: se a conta não puder ser criada (por exemplo, e-mail já usado), o docente também não é gravado. O e-mail (passo 8) só sai **depois do commit** (`@TransactionalEventListener(phase = AFTER_COMMIT)`): assim nunca chega convite de um cadastro que foi desfeito, e uma falha no envio não desfaz o cadastro, porque o administrador pode reenviar o convite (RN029).

## 10. Glossário PT → EN (D20)

O código é escrito em inglês; os requisitos, a documentação e as mensagens ao usuário, em português.

| Requisito / documento | Código |
|---|---|
| Estrutura Acadêmica / Identidade e Acesso / Espaços / Solicitações / Auditoria / núcleo compartilhado | `academic` / `identity` / `spaces` / `requests` / `audit` / `shared` |
| controle / serviço / persistência | `controller` / `service` / `persistence` |
| IES, reitor | `Institution`, `rector` |
| situação do cadastro (ativo / inativo), vigente (reitor, pró-reitor, coordenador) | `RegistrationStatus`, `current` (`isCurrent()`) |
| relógio da aplicação (data de hoje) | `Clock` (`ClockConfig`) |
| Pró-reitoria | `ProRectorate` |
| Centro Acadêmico (CA) | `AcademicCenter` |
| Curso, turno | `Course`, `Shift` |
| Docente, matrícula | `Professor`, `registrationNumber` |
| nomeação de pró-reitor, coordenador do CA, coordenador do curso, histórico de situação do docente | `ProRectorateAppointment`, `CenterCoordinator`, `CourseCoordinator`, `ProfessorStatusHistory` |
| API pública da Estrutura Acadêmica, resumo do docente | `AcademicApi`, `ProfessorSummary` |
| Usuário (conta de acesso), Perfil | `UserAccount`, `Role` |
| situação da conta (ativa / inativa; inativa não autentica, RN028) | `AccountStatus`: `ACTIVE` / `INACTIVE` |
| Administrador / Colaborador / Usuário (perfis) | `ADMIN` / `COLLABORATOR` / `USER` |
| regra de acesso por perfil (IDA-03) | `AccessProfiles` (`@PreAuthorize`) |
| conta do docente vista pelo admin: login, ativa, perfis, senha já definida (EST-11) | `AccountResponse` (`passwordDefined`); id da conta no docente: `ProfessorResponse.accountId` |
| ~~troca de senha obrigatória (`deveTrocarSenha`, D15)~~ (removida pela D25) | ~~`mustChangePassword`~~ |
| token de definição/redefinição de senha, finalidade convite / redefinição (D25) | `PasswordToken`, `PasswordTokenPurpose`: `INVITE` / `RESET` |
| Espaço acadêmico, laboratório de informática | `Space`, `ComputerLab` |
| API pública de Espaços, resumo do espaço, período reservado | `SpacesApi`, `SpaceSummary`, `ReservedPeriod` |
| novo software a instalar (enviado por Solicitações, RF036) | `NewInstalledSoftware` |
| tipo de espaço: laboratório / sala / auditório (RN011) | `LABORATORY` / `ROOM` / `AUDITORIUM` |
| situação do cadastro do espaço (ACTIVE = "disponível", RN012) | `SpaceStatus`: `ACTIVE` / `INACTIVE` |
| quem opera em Espaços (conta e CA do colaborador, RN015) | `SpaceActor` |
| obtém o colaborador a partir da conta do token (conta → docente → CA) | `SpaceActorResolver` |
| consulta de espaços ativos do CA (porta de Estrutura, implementada em Espaços, D28) | `CenterSpacesQuery`, `CenterSpacesQueryImpl` |
| tipo de computador, software instalado | `ComputerType`, `InstalledSoftware` |
| disciplina que usa o software (RF027) | `subject` (`subjects`) |
| tipo do software: Proprietário / Software Livre (RN014) | `LicenseType`: `PROPRIETARY` / `FREE` |
| Reserva de espaço, solicitação de software | `Reservation`, `SoftwareRequest` |
| solicitante (docente ativo da conta, com CA e IES; RF039, RN030) | `ProfessorSummary` (`AcademicApi.findActiveAccountProfessor`) |
| data de uso, hora inicial, hora final, data da solicitação | `usageDate`, `startTime`, `endTime`, `requestDate` |
| consulta de reservas do espaço (`ReservasDoEspacoConsulta`, D18) | `SpaceReservationsQuery` |
| Pendente / Aprovada / Reprovada / Cancelada / Finalizada / Instalada (D11) | `PENDING` / `APPROVED` / `REJECTED` / `CANCELED` / `FINISHED` / `INSTALLED` |
| item da solicitação de software | `SoftwareRequestItem` |
| ativo / inativo | `ACTIVE` / `INACTIVE` |
| justificativa | `justification` |
| log de auditoria, evento de auditoria, tipo de operação | `AuditLog`, `AuditEvent`, `OperationType` |
| autenticação / inclusão / alteração / inativação / aprovação / reprovação (RF021) | `AUTHENTICATION` / `CREATE` / `UPDATE` / `DEACTIVATE` / `APPROVE` / `REJECT` |
| API de contas | `AccountsApi` |
| resposta de erro da API, erro de campo (GES-06) | `ApiError`, `FieldMessage` |
| tratador global de erros | `GlobalExceptionHandler` |
| exceção de negócio, regra de negócio violada, conflito, recurso não encontrado | `BusinessException`, `BusinessRuleException`, `ConflictException`, `ResourceNotFoundException` |
| sanitização de texto, campo sem sanitização | `TextSanitizer`, `@NoSanitization` |

Termo novo no código: acrescente aqui no mesmo PR.
