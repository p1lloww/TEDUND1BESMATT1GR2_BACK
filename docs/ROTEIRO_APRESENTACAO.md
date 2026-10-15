# Roteiro da apresentação (QUA-04)

O que fazer antes da apresentação, o que já está no sistema quando ela começa e a ordem do que se mostra. A apresentação roda no **modo entrega** (`https://localhost`, D22, D23). Os dados vêm de duas fontes:

- o **seed do cenário** (EST-06, perfil `demo`), com parte das IES, CAs e cursos do enunciado ([Dados de demonstração](DADOS_DE_DEMONSTRACAO.md));
- o **`scripts/prepare-demo.sh`** (D44), que cria pela API uma conta de cada perfil, os espaços do colaborador e solicitações esperando análise.

O resto do enunciado é cadastrado ao vivo, como ele pede (D06).

| | |
|---|---|
| **Data e duração** | _a definir_ |
| **Endereços** | sistema em `https://localhost`; caixa do Mailpit em `http://localhost:8025` (D33) |
| **Senha das contas de exemplo** | `Demo@2026` (fictícia; muda com `DEMO_PASSWORD`) |

## 1. Preparação

Fazer no dia da apresentação, ou na véspera, na máquina que vai projetar. **Leva cerca de 5 minutos**, quase tudo na compilação.

```
.env com SCEA_PROFILES=prod,demo
   │
   ├─▶ down -v ──────────▶ banco apagado (o sistema não tem exclusão, D07: é o único jeito de começar limpo)
   ├─▶ up --build --wait ─▶ migrations + admin inicial + seed do cenário (EST-06)
   └─▶ prepare-demo.sh ───▶ contas de exemplo, espaços e solicitações pendentes (D44)
```

Na pasta `TEDUND1BESMATT1GR2_BACK`, com os dois repositórios na `main` atualizada:

```bash
git -C ../TEDUND1BESMATT1GR2_FRONT pull --ff-only && git pull --ff-only
# no .env: SCEA_PROFILES=prod,demo
docker compose -f docker-compose.yml down -v                 # apaga o banco
docker compose -f docker-compose.yml up -d --build --wait    # sobe tudo e roda o seed
scripts/prepare-demo.sh                                       # contas, espaços e solicitações
```

**Por que `prod,demo`:** os perfis do Spring se somam. O `prod` desliga o Swagger, como deve ser no modo entrega (GES-06, RNF028), e o `demo` liga o seed. Só `demo` substituiria o `prod`, e o Swagger ficaria ligado.

**Data das reservas:** o script marca as reservas de exemplo para **amanhã**. Para outra data, use `DEMO_DATE=AAAA-MM-DD scripts/prepare-demo.sh`, com o dia da apresentação ou um dia depois dele. A data de uso não pode estar no passado (RN017), e uma pendente com data já passada não seria aprovada.

O script termina com a tabela das contas e sai com erro na primeira etapa que falhar. Pode rodar de novo: o que já existe é reaproveitado, nada é duplicado.

**Checklist antes de começar:**

- [ ] `prepare-demo.sh` terminou com "Ready for the presentation".
- [ ] `https://localhost` abre: o aviso do certificado autoassinado já foi aceito no navegador que vai ser projetado.
- [ ] `http://localhost:8025` abre, com os dois convites do script na caixa.
- [ ] Login testado com as três contas (tabela da seção 3).
- [ ] Uma aba para cada perfil, aberta digitando o endereço, não com "duplicar aba". A sessão fica no `sessionStorage`, então cada aba tem a própria; a aba duplicada leva a sessão junto.
- [ ] Zoom do navegador em 125% ou mais, para o projetor.
- [ ] Este roteiro aberto num segundo monitor ou impresso.

## 2. O que já está no sistema

| Origem | O que existe |
|---|---|
| Migrations | Turnos (Matutino, Vespertino, Noturno) e tipos de computador (Desktop, All-in-one, Notebook, Workstation, Thin client) |
| Subida do back-end | Administrador inicial, com o e-mail e a senha do `.env` (D15, D25) |
| Seed do cenário (EST-06) | **UCSAL** e **UCB**; CAs **CEDU**, **CCET** e **CCNS** da UCSAL; cursos **Engenharia de Software**, **Direito** e **ADS** no CCET (D06: Direito no CCET, como no enunciado) |
| `prepare-demo.sh` (D44) | Docentes **Ana Paula Ribeiro** (Colaborador e Usuário) e **Bruno Carvalho Santos** (Usuário), ambos do CCET, com a senha definida pelo link do convite |
| | Espaços do CCET: **LAB-INF1** (laboratório de informática, Desktop, com Visual Studio Code, IntelliJ IDEA Community Edition e MATLAB), **SALA-101** (sala) e **AUD-CCET** (auditório) |
| | Solicitações do Bruno para a data das reservas: LAB-INF1 08:00–10:00 **aprovada**; LAB-INF1 09:00–11:00 **pendente**, sobreposta à aprovada; SALA-101 19:00–21:00 **pendente**; instalação do PostgreSQL no LAB-INF1 **pendente** |

E-mails e telefones são fictícios (`@demo.scea.local`). O enunciado traz só os nomes.

## 3. Contas por perfil

| Perfil | Login | Senha | Menu que vê |
|---|---|---|---|
| Administrador | `SCEA_ADMIN_EMAIL` do `.env` | `SCEA_ADMIN_PASSWORD` do `.env` | Estrutura, Auditoria |
| Colaborador (e Usuário, D04) | `ana.ribeiro@demo.scea.local` | `Demo@2026` | Espaços, Solicitações (com as abas de análise) |
| Usuário | `bruno.santos@demo.scea.local` | `Demo@2026` | Solicitações |
| Usuário criado ao vivo (bloco B) | `carla.mendes@demo.scea.local` | definida na hora, pelo convite | Solicitações |

A senha do Bruno muda no bloco F ("esqueci minha senha"). Depois dele, o login do Bruno é com a senha nova, e o `prepare-demo.sh` deixa de conseguir entrar com a conta dele até o banco ser recriado.

## 4. Cadastro ao vivo

O enunciado pede que parte das IES e dos CAs seja cadastrada durante a apresentação (D06). Cada item depende do anterior: IES, depois CA, depois curso.

| | Itens | Bloco |
|---|---|---|
| **Obrigatório** | IES **PUC-Rio** (Pontifícia Universidade Católica do Rio de Janeiro) → CA **CTC** (Centro Técnico Científico) → curso **Ciência da Computação** | A |
| **Se houver tempo** | CA **CHUM** (Cultura e Humanidades), na UCSAL | A |
| **Do cenário, não cadastrados** | PUC-SP; CCSA (UCSAL); CTCH (PUC-Rio); Engenharia de Controle e Automação (CTC) | — |

Dados sugeridos para digitar, todos fictícios menos os nomes:

| Cadastro | Campos |
|---|---|
| PUC-Rio | sigla `PUC-Rio`; nome `Pontifícia Universidade Católica do Rio de Janeiro`; e-mail `central@puc-rio.demo.scea.local`; telefone `2130000001` |
| CTC | IES PUC-Rio; nome `Centro Técnico Científico (CTC)`; e-mail `ctc@puc-rio.demo.scea.local`; telefone `2130000011` |
| Ciência da Computação | CA CTC; sigla `CC`; descrição `Ciência da Computação`; turnos Matutino e Noturno |
| CHUM | IES UCSAL; nome `Cultura e Humanidades (CHUM)`; e-mail `chum@ucsal.demo.scea.local`; telefone `7130000014` |
| Docente Carla Mendes | CA CTC; matrícula `PUC-2026-001`; nome `Carla Mendes`; e-mail `carla.mendes@demo.scea.local`; telefone `21999990001` |

O CA não tem campo de sigla, então a sigla vai no nome, como no seed.

## 5. Ordem da demonstração

```
A  ADMINISTRADOR ─▶ estrutura ao vivo: PUC-Rio ─▶ CTC ─▶ Ciência da Computação     (RF004–RF014, D06)
B  ADMINISTRADOR ─▶ docente ao vivo ─▶ convite no Mailpit ─▶ Carla define a senha  (RF015, RF048, D25)
                    └─▶ Carla entra e não vê os espaços da UCSAL                     (D26)
C  ADMINISTRADOR ─▶ perfis de um docente, relatórios em PDF, auditoria             (RF019, RF021–RF024)
D  COLABORADOR ──▶ espaços ─▶ aprova, recebe 409 na sobreposta, reprova com motivo (RF030–RF032, RN019, RN021)
                  └─▶ aprova e instala o software pedido                           (RF033, RF034, RF036)
E  USUÁRIO ──────▶ consulta ─▶ pede reserva ─▶ vê a reprovação ─▶ libera            (RF038, RF039, RF042, RF043)
F  USUÁRIO ──────▶ "esqueci minha senha" ─▶ link no Mailpit ─▶ senha nova ─▶ login  (RF050, D25, D34)
G  ENCERRAMENTO ─▶ evidências: fluxo ponta a ponta, tempos e restrições de acesso   (QUA-01, QUA-02)
```

| Bloco | Tempo | Quem apresenta |
|---|---|---|
| A. Estrutura ao vivo | _a definir_ | _a definir_ |
| B. Docente ao vivo e convite | _a definir_ | _a definir_ |
| C. Perfis, relatórios e auditoria | _a definir_ | _a definir_ |
| D. Colaborador | _a definir_ | _a definir_ |
| E. Usuário | _a definir_ | _a definir_ |
| F. Esqueci minha senha | _a definir_ | _a definir_ |
| G. Encerramento | _a definir_ | _a definir_ |

### A. Administrador: estrutura ao vivo

Aba do administrador. Menu **Estrutura**.

1. **IES** → lista com UCSAL e UCB, vindas do seed. Cadastrar a **PUC-Rio** (`/academic/institutions/new`).
2. Mostrar uma regra do back-end: cadastrar outra IES com a sigla `UCSAL`. O cadastro é recusado com a mensagem do back-end "Já existe uma IES com esta sigla." (RNF022).
3. **Centros acadêmicos** → cadastrar o **CTC** na PUC-Rio (`/academic/centers/new`). Se houver tempo, o **CHUM** na UCSAL.
4. **Cursos** → cadastrar **Ciência da Computação** no CTC (`/academic/courses/new`). Na lista, mostrar o Direito ligado ao CCET, como no enunciado, e os filtros por nome, sigla, vínculo e situação (RF020).
5. Opcional: no detalhe da PUC-Rio, registrar o reitor e uma pró-reitoria (RF005, RF006). São dados cadastrais da IES, sem acesso ao sistema.

### B. Administrador: docente ao vivo e convite por e-mail

1. **Docentes** → cadastrar **Carla Mendes** no CTC (`/academic/professors/new`, RF015). A conta nasce **sem senha** e com o perfil Usuário (D04, D25). No detalhe, a seção "Conta de acesso" mostra **Convite pendente**.
2. Abrir **`http://localhost:8025`**. O convite da Carla está no topo. Mostrar o texto: o link vale **48 horas** e funciona uma vez.
3. Clicar no link. Ele abre `https://localhost/set-password?token=...` (D43). Definir a senha, de 8 a 72 caracteres (RF048, D31).
4. Numa aba nova, entrar como Carla. Ela vê só **Solicitações**. Em **Espaços** não aparece nenhum espaço da UCSAL: o usuário só vê espaços da própria IES (D26), e a PUC-Rio ainda não tem nenhum.
5. Opcional: voltar ao detalhe da Carla, como administrador. A senha aparece como **Definida pelo docente**, e o botão passou de **Reenviar convite** para **Enviar link de redefinição** (RF049). O administrador nunca vê nem define a senha de ninguém (D25).

### C. Administrador: perfis, relatórios e auditoria

1. **Docentes** → **Ana Paula Ribeiro** → seção **Perfis**: Colaborador e Usuário. Explicar que o perfil Colaborador é sempre atribuído à mão (RF019) e que é possível acumular perfis (RF002).
2. **Relatórios** → **estrutura** (IES, CAs e cursos com os vínculos) e **docentes**: em tela e em PDF, com o administrador que emitiu e a data e hora (RF023, RF024, D41). Os cadastros do bloco A já aparecem.
3. Menu **Auditoria** → filtrar pelos cadastros do bloco A: usuário, data e hora, operação e valores novos (RF021, RF022, D08). Os registros do seed aparecem sem usuário, porque a carga roda na subida, sem ninguém logado.

### D. Colaborador: espaços e análise

Aba nova, login como **Ana** (`ana.ribeiro@demo.scea.local`).

1. **Espaços** → LAB-INF1, SALA-101 e AUD-CCET, todos do CCET, o CA da Ana (RN013, RN015). No detalhe do **LAB-INF1**: tipo de computador e softwares instalados, com URL, tipo da licença, objetivo e disciplinas (RF026, RF027, RN014).
2. **Solicitações** → **Analisar reservas**: duas pendentes do Bruno (RF030).
   1. **Aprovar** a do LAB-INF1 09:00–11:00. O sistema recusa (**409**): o período se sobrepõe à reserva aprovada de 08:00–10:00 (RN019, D36).
   2. **Reprovar** a mesma, primeiro sem justificativa. O sistema recusa (RN021). Depois, com a justificativa "Horário já reservado".
   3. **Aprovar** a da SALA-101 19:00–21:00.
3. **Analisar software** → **Aprovar** o PostgreSQL do LAB-INF1 (RF033, RF034). A solicitação passa para **Aguardando instalação**, e lá **Concluir instalação**. O PostgreSQL entra sozinho nos softwares instalados do LAB-INF1 (RF036).
4. Opcional: **Relatório do CA**, em tela e em PDF (RF037, D40).

### E. Usuário: consulta, pedido e liberação

Aba nova, login como **Bruno** (`bruno.santos@demo.scea.local`).

1. **Espaços** (`/requests/spaces`) → os espaços da UCSAL, com os períodos já reservados na data das reservas: LAB-INF1 08:00–10:00 e SALA-101 19:00–21:00 (RF038, RN020, D39). Quem reservou não aparece.
2. **Reservas** → nova reserva do **AUD-CCET** na mesma data. Ela nasce **Pendente** (RF039).
3. Na lista, a reserva **Reprovada** mostra a justificativa da Ana (RF042).
4. Na reserva do LAB-INF1 08:00–10:00, **Confirmar liberação**. Ela fica **Finalizada** e o período volta a ficar livre na consulta (RF043, RN023, RN024).
5. Opcional: **Meu relatório**, em tela e em PDF (RF047, D40).

### F. "Esqueci minha senha" pelo Mailpit

1. Sair da conta do Bruno. Na tela de login, **Esqueci minha senha** (`/forgot-password`). Informar `bruno.santos@demo.scea.local`.
2. A resposta é a mesma exista ou não a conta, para não revelar quais e-mails têm cadastro (RF050, D25). Para mostrar, pedir também para `ninguem@demo.scea.local`: a mensagem é igual.
3. Em `http://localhost:8025`, abrir o e-mail de redefinição. O link vale **1 hora**.
4. Definir a senha nova e entrar com ela. A senha antiga deixa de funcionar.

**Atenção:** o sistema aceita **um pedido por minuto por conta** (D34). Um segundo pedido logo em seguida recebe a mesma resposta, mas não gera e-mail novo; o primeiro link continua valendo. O e-mail sai depois da resposta, então pode levar um ou dois segundos para aparecer na caixa.

### G. Encerramento

- **Fluxo ponta a ponta e tempos:** [Teste ponta a ponta](TESTE_PONTA_A_PONTA.md) (QUA-01). São 83 checagens sem falha, e 95% das requisições respondem em até 17 ms; o limite do RNF024 é 3 s.
- **Restrições de acesso:** [Verificação das restrições de acesso](VERIFICACAO_ACESSO.md) (QUA-02). HTTPS, CORS, token, back-end e banco sem porta exposta.
- **Arquitetura e documentos:** modelo C4, diagramas de classes e Documento de Requisitos v1.2, em `docs/`.

## 6. Plano B

| Se acontecer | O que fazer |
|---|---|
| A página não abre ou dá erro 502 | `docker compose -f docker-compose.yml ps`: os quatro containers precisam estar `healthy`. Ver `docker compose -f docker-compose.yml logs backend`. |
| O e-mail não aparece no Mailpit | Esperar alguns segundos e recarregar a caixa. No "esqueci minha senha", lembrar do limite de um pedido por minuto (D34). No convite, usar **Reenviar convite** no detalhe do docente. |
| O link do e-mail diz que expirou ou já foi usado | Cada link funciona uma vez. Pedir um novo: **Reenviar convite** ou **Esqueci minha senha**. |
| Login de uma conta de exemplo falha | Conferir se foi a conta que trocou de senha no bloco F. Se não, rodar `scripts/prepare-demo.sh` de novo: ele aponta a etapa que falha. |
| A aprovação da SALA-101 ou do LAB-INF1 é recusada por data | A data das reservas ficou no passado. Pedir uma reserva nova pela tela, ou recriar os dados com `DEMO_DATE`. |
| Algo quebra no meio e não há tempo de corrigir | Mostrar a evidência do QUA-01: o roteiro e a saída da última execução em [Teste ponta a ponta](TESTE_PONTA_A_PONTA.md), que cobrem o mesmo fluxo com os três perfis. |

Para voltar ao estado inicial, refazer a seção 1 inteira (`down -v`, `up`, script).

## 7. Fora do roteiro

São funções que existem e têm teste, mas que ficam fora da demonstração por tempo:

- edição e inativação de cadastros;
- coordenador de CA e de curso;
- edição e cancelamento de solicitações;
- inativação de espaço com reservas futuras (D38).

Se o professor pedir, todas estão no menu do perfil correspondente.
