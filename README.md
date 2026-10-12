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

- [Documento de Requisitos](docs/Documento_de_Requisitos_SCEA_v1_2.md): RF, RNF e RN. Os IDs são citados nas issues e no código.
- [Decisões](docs/DECISOES.md): decisões D01 em diante sobre ambiguidades do cenário, arquitetura e processo.
- [Guia do Sistema](docs/GUIA_DO_SISTEMA.md): o sistema explicado para quem vai programar nele (módulos, camadas, chamada × evento, glossário PT → EN).
- [Dados de demonstração](docs/DADOS_DE_DEMONSTRACAO.md): seed do cenário (perfil `demo`) e o que fica para o cadastro ao vivo.

## Como rodar

Pré-requisito: JDK 21 ou superior e Docker. Maven não precisa estar instalado (use o wrapper).

```bash
cp .env.example .env     # uma vez; troque as senhas
docker compose up -d     # PostgreSQL e Mailpit (os testes usam os dois)
./mvnw verify            # compila e roda os testes
./mvnw spring-boot:run   # sobe a aplicação em http://localhost:8080
```

No Windows, use `mvnw.cmd` no lugar de `./mvnw`. Pela IDE, rode a classe `br.edu.ucsal.as.scea.SceaApplication`.

Ainda não há endpoints: um `404` em `http://localhost:8080/` é o esperado neste momento.

**E-mails em desenvolvimento** (GES-10, D25, RNF029): o back-end envia o convite e a redefinição de senha por SMTP para o **Mailpit** do Docker Compose, que guarda as mensagens e não entrega nada para fora. Para ler os e-mails e clicar nos links, abra a caixa web em `http://localhost:8025`. O servidor SMTP vem só das variáveis `SMTP_*` do `.env`.

## Rodar o sistema completo, em HTTPS

É o **modo entrega** (GES-09, D23, RNF013): front, back, banco e Mailpit em containers, com o proxy Nginx como única porta de entrada. Precisa só do Docker e do [repositório do front](https://github.com/p1lloww/TEDUND1BESMATT1GR2_FRONT) clonado na pasta ao lado (ou em outro lugar, apontado por `FRONT_DIR` no `.env`).

```bash
cp .env.example .env                                         # uma vez; troque as senhas
docker compose -f docker-compose.yml up -d --build --wait    # o -f é o que escolhe o modo entrega
docker compose -f docker-compose.yml down                    # desliga
```

```
navegador ──http://localhost──▶ proxy ──▶ 301 para https://localhost
navegador ──https://localhost─▶ proxy (Nginx, TLS)
                                  ├─▶ /        → arquivos do Angular (rota do SPA cai no index.html)
                                  └─▶ /api/**  → back-end, sem o /api ──▶ banco e Mailpit
```

- **Endereço:** `https://localhost`. O certificado é autoassinado, criado na primeira subida em `docker/proxy/certs/` (fora do git). O navegador mostra um aviso uma vez: avance. Para não ter o aviso, coloque nessa pasta um par do [mkcert](https://github.com/FiloSottile/mkcert) como `scea.crt` e `scea.key`.
- **Portas:** só o proxy publica as do sistema (80 e 443). O back-end e o banco não têm porta: `localhost:8080` e `localhost:5432` recusam a conexão. Se a 80 ou a 443 estiverem ocupadas, use `HTTP_PORT`, `HTTPS_PORT` e `SCEA_PUBLIC_URL` do `.env`.
- **E-mails:** a caixa do Mailpit fica em `http://localhost:8025`, acessível só desta máquina (D33). Os links do convite e da redefinição já apontam para `https://localhost`.
- **Swagger:** desligado neste modo (perfil `prod`).
- **Restrições de acesso** (QUA-02; RNF011, RNF012, RNF013): com o sistema no ar, `scripts/verify-access.sh` confere o HTTPS, o CORS, o token e as portas, e sai com erro se algo estiver aberto. Resultados e limites conhecidos em [Verificação das restrições de acesso](docs/VERIFICACAO_ACESSO.md).
- **Dados do cenário:** `SCEA_PROFILES=prod,demo` no `.env` roda o [seed de demonstração](docs/DADOS_DE_DEMONSTRACAO.md).

Sem o `-f`, o `docker compose up` mescla o `docker-compose.override.yml` e sobe o **modo desenvolvimento** da seção anterior: só banco e Mailpit, com portas em `127.0.0.1`, para o back-end na IDE e o front no `ng serve`.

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
- **Dados sensíveis fora dos logs**: senhas e hashes nunca aparecem em `toString`, logs ou eventos de auditoria (RNF009, RN026).
- **Autorização** (IDA-03, RNF010): toda rota exige token, exceto o login e a definição de senha pelo link do e-mail (`POST /auth/password`). Cada controller declara o perfil com `@PreAuthorize(AccessProfiles.ADMIN | COLLABORATOR | USER)`, na classe ou em cada método; o `ControllerAuthorizationTest` falha se uma rota nova ficar sem perfil. O CORS aceita só a origem do front (`SCEA_FRONT_ORIGIN`, padrão `http://localhost:4200`).
- **Sessão e logout** (IDA-04, RF003, RNF014): o token expira em `SCEA_JWT_EXPIRATION` (padrão 1 hora). Cada conta tem uma versão de token (`token_version`), gravada no token na claim `ver`; a cada requisição o `TokenVersionValidator` confere se a conta existe, está ativa e ainda tem essa versão. `POST /auth/logout` soma 1 à versão e revoga todos os tokens já emitidos da conta (o mesmo acontece ao revogar um perfil). Token expirado, revogado ou de conta inativada recebe 401.
- **Conta do docente na tela do admin** (EST-11, RF019, D25): o `ProfessorResponse` traz o `accountId`, obtido pela `AccountsApi` (uma consulta por página da listagem). `GET /accounts/{id}` (só Administrador) devolve login, se a conta está ativa, os perfis e `passwordDefined`: `false` enquanto o convite está pendente (a tela oferece "Reenviar convite"), `true` depois que a senha foi definida ("Enviar link de redefinição"). Nada de hash, token ou versão do token (RNF009).
- **Solicitação de reserva** (SOL-02, RF039, RN016 a RN018, RN030): `POST /reservations`, perfil Usuário. O corpo traz só o espaço, a data de uso e as horas; o solicitante, o nome, o CA e a data da solicitação vêm da conta do token pela `AcademicApi` (D06). O espaço deve existir, estar ativo e ser da mesma IES do CA do docente (D26); conta sem docente ativo não solicita. Hora final > hora inicial e data de uso >= hoje são regras da entidade `Reservation` (D24), repetidas por `CHECK` no banco. A reserva nasce Pendente.
- **Convite e definição de senha** (IDA-07, D25, RN026): o cadastro do docente cria a conta sem senha pela `AccountsApi`, na mesma transação, e o `PasswordTokenService` gera o token do convite (aleatório, 48 h, uso único). No banco fica só o SHA-256 do token. Depois do commit, o `PasswordLinkMailer` envia o link `SCEA_FRONT_URL/definir-senha?token=...` (padrão `http://localhost:4200`); a falha no envio não desfaz o cadastro e fica na auditoria. O docente define a senha em `POST /auth/password` (8 a 72 caracteres, D31). Um link novo, a troca de e-mail e a inativação revogam os links pendentes.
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
