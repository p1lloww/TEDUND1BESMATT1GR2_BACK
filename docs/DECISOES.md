# Decisões e Premissas — Sistema de Controle de Espaços Acadêmicos (SCEA, TED, 1ª unidade)

Registro das ambiguidades do cenário e da decisão do grupo para cada uma. As decisões abaixo já estão refletidas no **Documento de Requisitos SCEA v1.0** (IDs RF, RNF e RN citados em cada item; a Seção 6 do documento lista as premissas).

Toda decisão nova entra aqui com a data. Se uma decisão mudar, não apague a antiga: marque como **substituída** e aponte a nova (ver "Histórico de mudanças" no fim).

Última atualização: 01/10/2026 (D12 a D14)

---

## D01 — Disponibilidade do espaço é calculada por data e horário
- **Origem:** Colaborador (status "disponível" ao cadastrar; "indisponível" após aprovação) e Usuário ("apenas espaços com status disponível podem receber aprovação"; exemplo de 13/03/2026, 07:00–09:30; confirmação de liberação volta o status para "disponível").
- **Conflito:** se o status fosse um campo único do espaço, uma aprovação deixaria a sala indisponível para todos os outros dias e horários, o que contradiz o exemplo do enunciado.
- **Decisão:** o espaço guarda apenas o status de cadastro (disponível ao ser criado; inativo por manutenção ou desativação). A disponibilidade é **calculada a partir das reservas aprovadas ativas**: o espaço é indisponível em uma data e faixa de horário se existir reserva ativa que se sobreponha (total ou parcialmente). Fora disso está disponível.
- **Confirmação de liberação:** encerra a reserva (status "Finalizada"), que deixa de contar no cálculo, liberando o período antes do horário previsto.
- **Consequência no sistema:** deve existir consulta de disponibilidade (tela e endpoint) que mostre "disponível" ou "indisponível" para o dia e a faixa pesquisados.
- **Documento:** RN012, RN018, RN019, RN020; Seção 6, item 1.
- **Situação:** decisão fechada pelo grupo. O enunciado fala em status sendo "modificado"; o risco foi mitigado com a premissa registrada no documento e com mensagem ao professor.

## D02 — Sobreposição de horários
- **Decisão:** intervalo fechado no início e aberto no fim. Reserva 07:00–09:30 e outra iniciando às 09:30 **não** conflitam.
- **Documento:** RN019.

## D03 — Solicitação de software é independente da solicitação de espaço
- **Origem:** o Usuário tem itens separados para solicitação de espaço e para instalação de software; o Colaborador aprova ou reprova cada uma com justificativa própria.
- **Decisão:** duas entidades independentes, cada uma com seu ciclo de aprovação (D11). A solicitação de software **não depende** de reserva aprovada: exige apenas que o espaço seja um **laboratório de informática ativo**.
- **Efeito da aprovação:** a solicitação aprovada segue para a etapa de instalação. O colaborador registra a conclusão e só então o software entra na lista de softwares do laboratório (status "Instalada").
- **Documento:** RF034, RF036, RF044, RN014, RN024, RN025; Seção 6, itens 9 e 11.
- **Ideia de UX (não é requisito):** a tela de reserva de laboratório pode oferecer atalho para criar solicitações de software, sem vínculo de dados entre elas.

## D04 — Perfis e cadastro de pessoas
- **Origem:** cabeçalhos "Colaborador (Docentes Coordenadores de CA)" e "Usuário (Docentes Cadastrados)"; perfis acumuláveis.
- **Decisão:** o administrador cadastra docentes (RF015) e atribui perfis (RF019). Todo docente ativo tem o perfil Usuário. O perfil Colaborador é acrescentado aos docentes coordenadores de CA. Um docente pode acumular perfis (relação muitos-para-muitos entre usuário e perfil, RF002).
- **Reitor e pró-reitores:** informações cadastrais da IES (RF005, RF006), sem acesso ao sistema por essa condição.
- **Pró-reitoria:** nome e pró-reitor nomeado. **Turnos** dos cursos e **tipo de computador** dos laboratórios: listas configuráveis.
- **Documento:** Seção 6, itens 2, 6 e 10.

## D05 — Termos
- **Decisão:** "Escola" e "Centro Acadêmico (CA)" são a mesma entidade. Padronizar **Centro Acadêmico (CA)** nos documentos.
- **Documento:** RN004; Seção 6, item 5.

## D06 — Correções de redação do enunciado
- Na solicitação do Usuário, "colaborador que solicita" é lido como **Usuário que solicita** (dados preenchidos automaticamente, RF039).
- No relatório do Usuário, "o colaborador deverá emitir" é lido como: o Usuário **emite relatório das próprias solicitações** (RF047).
- Dados de teste (ex.: Direito vinculado ao CCET) são cadastrados exatamente como no enunciado.
- **Documento:** Seção 6, itens 3 e 4.

## D07 — Exclusão
- **Decisão:** não há exclusão. Todas as entidades usam **inativação lógica**, o que atende a regra de não excluir cadastros com histórico. Cadastro inativo não recebe novos vínculos.
- **Documento:** RN007, RN008; Seção 6, item 8.

## D08 — Auditoria e relatórios
- **Auditoria:** registrar automaticamente autenticação, inclusão, alteração, inativação, aprovação e reprovação, com usuário, data e hora, tipo de operação, entidade afetada e valores anteriores e novos. Logs não podem ser alterados nem excluídos pela aplicação.
- **Relatórios:** exibidos em tela **e exportáveis em PDF** (exigência do RNF006; esta decisão substitui a versão anterior, que tratava o PDF como extra). Relatórios do administrador trazem o responsável e a data e hora de emissão.
- **Documento:** RF021, RF022, RNF006, RNF016, RN010.

## D09 — Restrição de acesso ao back-end e ao banco
- **Decisão técnica do grupo, não é dúvida de requisito.** Abordagem: CORS restrito à origem do front, JWT com Spring Security persistido em banco, e back-end e PostgreSQL em rede interna (sem porta exposta ao exterior), com HTTPS. Detalhar no C4 (nível de containers).
- **Documento:** RNF007, RNF008, RNF010 a RNF013.

## D10 — Inativação de espaço com reservas futuras aprovadas
- **Origem:** o cenário não define o que acontece com reservas futuras já aprovadas quando um espaço é inativado (ex.: manutenção).
- **Decisão:** o sistema alerta o colaborador sobre as reservas afetadas e exige confirmação antes da inativação.
- **Documento:** RF029, RNF004; Seção 6, item 7.

## D11 — Ciclos de status das solicitações
- **Reserva de espaço:** Pendente → Aprovada, Reprovada ou Cancelada; Aprovada → Finalizada (após a confirmação de liberação).
- **Instalação de software:** Pendente → Aprovada, Reprovada ou Cancelada; Aprovada → Instalada.
- **Regras:** o autor só edita ou cancela enquanto "Pendente"; reprovação exige justificativa; só o autor de reserva aprovada confirma a liberação.
- **Documento:** RN021, RN022, RN023, RN024.

## D12 — Repositórios no GitHub do grupo (mudança do demandante)
- **Origem:** mensagem do professor em 30/09/2026. O GitHub Classroom antigo foi descontinuado, então os repositórios da UCSal deixam de ser usados e o formulário de usuários do Git não é mais necessário.
- **Conflito:** o cenário original e o RNF023 (v1.0) exigiam os repositórios da UCSal.
- **Decisão:** o grupo cria **dois repositórios privados** no GitHub, `TEDUND1BESMATT1GR2_BACK` e `TEDUND1BESMATT1GR2_FRONT` (grupo 2), com acesso para os integrantes e para o professor (usuário **fcatv**) nos dois. Os repositórios ficam na conta do Scrum Master (Robson).
- **Não é substituição de decisão do grupo:** a mudança vem do demandante e prevalece sobre o texto do cenário. O cenário original permanece como está, e esta decisão o complementa.
- **Consequência para o Kanban:** a gestão de tarefas pode usar GitHub Projects com issues criadas em lote via `gh`. Os devs precisam aceitar o convite de colaborador.
- **Documento:** RNF023 reescrito (ver histórico).
- **Situação:** fechada. Número do grupo (2) já aplicado no RNF023. Pendente apenas criar os repositórios.

## D13 — Gestão de tarefas no GitHub Projects
- **Decisão:** Kanban em um GitHub Project de usuário (conta do Scrum Master) que agrega os dois repositórios. Issues de back-end, modelagem e documentação ficam no repo BACK; issues de front-end e design ficam no repo FRONT; issues que cruzam os dois lados (C4, Requisitos, Distribuição de Tarefas, Formulário) ficam no BACK.
- **Sprints:** campo "Sprint" no próprio Project (não milestones, que são por repositório). Issues criadas em lote via `gh`.
- **Acesso:** devs e professor (fcatv) são colaboradores nos dois repos e no Project.
- **Situação:** fechada.

## D14 — Escopo e prazo da 1ª unidade
- **Origem:** informação do grupo em 01/10/2026.
- **Decisão:** a 1ª unidade entrega o sistema completo conforme o cenário (back-end, front-end e banco), além dos 4 artefatos do formulário. Prazo final: **16/10/2026**. O trabalho é dividido em mini sprints no GitHub Project (D13), com atividades distribuídas entre os 4 devs e o Scrum Master.
- **Observação:** a lista de entregáveis do formulário cita só documentos; o código é entregue pelos repositórios BACK e FRONT (RNF023). Se surgir dúvida sobre o que é avaliado em código, perguntar ao professor pelo classroom.
- **Situação:** fechada como premissa do grupo.

---

## Pontos a conferir
- O Documento de Requisitos cita itens numerados do cenário original (3.1, 10.1, 12.1). Conferir no cenário original, pois a numeração se perdeu na extração do .docx.

## Pendências com o professor
- Nenhuma. Todas as decisões (D01 a D14) estão fechadas. A D01 foi informada ao professor por mensagem; se ele vier a discordar, ajustar RN019, RN020 e a Seção 6 do documento e registrar a mudança no histórico.

## Histórico de mudanças
- **01/10/2026 — D13 e D14 novas:** GitHub Projects como Kanban; escopo (sistema completo) e prazo (16/10/2026) da 1ª unidade. Número do grupo (2) aplicado no RNF023 e na D12.
- **30/09/2026 — D12 nova:** repositórios passam a ser privados no GitHub do grupo, com o professor (fcatv) como colaborador. RNF023 do Documento de Requisitos reescrito de acordo; cenário original não alterado.
- **30/09/2026 — D03 substituída:** a versão anterior previa vínculo opcional entre solicitação de software e de espaço, e inclusão do software na lista do laboratório já na aprovação. Passou a seguir o documento: solicitações independentes e inclusão na lista só após a conclusão da instalação.
- **30/09/2026 — D08 ajustada:** exportação em PDF deixou de ser extra (RNF006).
- **30/09/2026 — D04, D02, D01:** detalhados conforme a Seção 6 e as RN019 e RN020 do documento.
- **30/09/2026 — D10 e D11:** novas.
- **30/09/2026 — D01 fechada:** deixou de ser tratada como pendência com o professor. Campo "Equipe" do Documento de Requisitos preenchido (Robson Santos, Scrum Master; Carlos Henrique, Matheus Pombo, Caique Souza e Edson Abdon).
