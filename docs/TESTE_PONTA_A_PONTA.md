# Teste ponta a ponta do fluxo principal e tempos de resposta (QUA-01)

Evidência, para a apresentação, de que o fluxo principal do SCEA funciona do começo ao fim com os **três perfis** e de que consultas e cadastros respondem dentro do limite do RNF024. Tudo aqui foi medido no **modo entrega** (`docker compose -f docker-compose.yml`, D22), passando pelo proxy em HTTPS, pelo script [`scripts/verify-main-flow.sh`](../scripts/verify-main-flow.sh), que qualquer pessoa do grupo pode rodar de novo.

| O que se quer provar | Como foi conferido | Resultado |
|---|---|---|
| O fluxo estrutura → espaço → reserva → aprovação → liberação funciona com três pessoas diferentes | Administrador, colaborador e usuário, cada um com a própria conta, pela API (blocos 1 a 5) e pelas telas | ✅ |
| Cada perfil só alcança as próprias funções (RF003) e as regras ficam no back-end (RNF022) | Tentativas fora do perfil e fora das regras, feitas direto na API, sem o front (blocos 3 a 6) | ✅ |
| **RNF024:** consultas e cadastros em até 3 s em 95% das requisições | 641 consultas e 41 cadastros e alterações cronometrados (blocos 7 e 9) | ✅ 95% em até 17 ms |

**Última execução:** 13/10/2026, 21:52 (BRT), sobre o commit `6e08af1` da `main` do back-end e o `ab0c923` da `main` do front: **83 checagens, 0 falhas**. O `scripts/verify-access.sh` (QUA-02) foi rodado em seguida, no mesmo ambiente: 43 checagens, 0 falhas.

## O roteiro

```
ADMINISTRADOR (administrador inicial do .env)                                     [bloco 1]
  ├─▶ cadastra a IES ─▶ o CA ─▶ o curso                                (RF004 a RF014)
  ├─▶ cadastra dois docentes ──▶ convite no Mailpit ──▶ cada um define a senha   (D25)
  └─▶ atribui o perfil Colaborador a um deles (o outro nasce só Usuário)        (RF019)

COLABORADOR                                                                       [bloco 2]
  └─▶ cadastra o laboratório do seu CA ─▶ marca como de informática
                                               (RN012, RN013, RN014, RN015)
USUÁRIO                                                                           [bloco 3]
  ├─▶ consulta os espaços da IES                                         (D26, D39)
  └─▶ pede 08:00–10:00 e 09:00–11:00 do mesmo dia (as duas ficam Pendentes)
        ├─ hora final antes da inicial ─▶ recusada                          (RN017)
        └─ data de uso no passado ─────▶ recusada                           (RN017)
COLABORADOR                                                                       [bloco 4]
  ├─▶ vê as duas pendentes do CA ─▶ aprova a primeira                (RN020, D36)
  ├─▶ tenta aprovar a sobreposta ─▶ 409                                     (RN019)
  └─▶ reprova: sem justificativa ─▶ recusada; com justificativa ─▶ Reprovada (RN021)

USUÁRIO                                                                           [bloco 5]
  ├─▶ o período aparece ocupado na consulta                                 (RN020)
  ├─▶ quem não é o autor tenta confirmar a liberação ─▶ recusado            (RN023)
  ├─▶ o autor confirma a liberação ─▶ Finalizada                            (RN024)
  └─▶ o período volta a ficar disponível; vê a justificativa da reprovada

CADA PERFIL NO SEU LUGAR                                                          [bloco 6]
  ├─ usuário na estrutura, nos espaços e na aprovação ──▶ 403
  ├─ colaborador na estrutura e na auditoria ───────────▶ 403
  ├─ administrador nos espaços e pedindo reserva ───────▶ 403
  └─ auditoria: pedido, aprovação e liberação da reserva registrados        (RF021)

TEMPOS ─▶ 30 repetições de cada consulta + 10 pedidos e cancelamentos             [bloco 7]
LIMPEZA ─▶ inativa o laboratório, os docentes, o curso, o CA e a IES              [bloco 8]
LIMITE ─▶ percentil 95 de consultas, de cadastros e do total ≤ 3 s                [bloco 9]
```

As recusas do roteiro são respostas do back-end a chamadas feitas sem o front: é a evidência de que as regras e validações não dependem da tela (RNF022).

## Tempos de resposta (RNF024)

O RNF024 pede resposta em até 3 segundos em 95% das requisições, "em condições normais de uso". O que isso significa nesta medição está na **D42**: um usuário por vez, 30 amostras de cada consulta, base com os dados do roteiro somados aos que já estavam no banco. O tempo é o total visto por quem chama (`time_total` do curl), incluindo o TLS e o proxy.

| Grupo | Requisições | Mediana | Percentil 95 | Mais lenta | Limite |
|---|---|---|---|---|---|
| Consultas (listas, detalhes, disponibilidade, relatórios em JSON e em PDF) | 641 | 4 ms | 5 ms | 8 ms | 3000 ms |
| Cadastros e alterações (inclusão, aprovação, reprovação, liberação, inativação) | 41 | 8 ms | 17 ms | 57 ms | 3000 ms |
| Todas as requisições da execução, com os logins e as recusas | 699 | 4 ms | 8 ms | 98 ms | 3000 ms |

As requisições mais lentas são as que calculam o hash da senha (BCrypt): o login (mediana de 57 ms, a mais lenta com 98 ms) e a definição de senha pelo convite (57 ms). O login não é consulta nem cadastro e entra só na linha do total. Os relatórios em PDF respondem em até 8 ms. A tabela por rota está na saída do script, no fim deste documento.

Banco ao fim da medição: 15 IES, 13 CAs, 7 cursos, 33 docentes e cerca de 2.200 eventos de auditoria (banco de desenvolvimento do grupo, com os registros de testes anteriores). Máquina: AMD Ryzen 5 7600X (12 threads), 16 GB, Linux, tudo no mesmo computador.

## Pelas telas

O mesmo roteiro foi repetido no navegador (Chrome sem interface, dirigido por script), contra `https://localhost`, com **login pela tela** em três sessões separadas: 17 passos, nenhum erro no console.

| Perfil | O que fez pela tela | Menu que o perfil vê |
|---|---|---|
| Administrador | Entrou, cadastrou os dois docentes, atribuiu o perfil Colaborador, tentou abrir a manutenção de espaços (acesso negado) e consultou a auditoria | Estrutura, Identidade, Auditoria |
| Colaborador | Definiu a senha pelo link do convite, entrou, cadastrou o laboratório, marcou como de informática e aprovou a reserva | Espaços, Solicitações |
| Usuário | Definiu a senha pelo link do convite, entrou, achou o laboratório na consulta, pediu a reserva e confirmou a liberação | Solicitações |

O link do e-mail de convite aponta para `https://localhost`, o endereço público do modo entrega. A passagem pelas telas é uma conferência manual assistida: o roteiro e as capturas ficam fora do repositório (documentos e scripts de apoio do Scrum Master), e o que vale como evidência repetível é o script deste repositório.

## Como reproduzir

Precisa de `bash`, `curl` e `jq`, e do sistema no ar no modo entrega (ver "Como executar o sistema" no [README](../README.md)).

```bash
docker compose -f docker-compose.yml up -d --build --wait    # modo entrega
scripts/verify-main-flow.sh                                  # código de saída 0 só se tudo passar
```

O script lê do `.env` o administrador inicial, o endereço público (`SCEA_PUBLIC_URL`) e a porta da caixa do Mailpit (`MAILPIT_UI_PORT`). `QUERY_SAMPLES` e `WRITE_SAMPLES` mudam o número de amostras (padrão: 30 e 10). Leva cerca de 10 segundos.

**O script grava dados.** Cada execução cadastra uma IES, um CA, um curso, dois docentes, um laboratório e 12 reservas, todos com "QUA-01" e a hora da execução no nome, e **inativa tudo no fim**: o sistema não tem exclusão (D07). Os registros inativos e os eventos de auditoria ficam no banco. Para a apresentação começar limpa, recrie o banco antes (`docker compose -f docker-compose.yml down -v` e suba de novo).

## Limites conhecidos

- **Não é teste de carga.** Um usuário por vez, no mesmo computador do sistema, sem rede no caminho (D42). O resultado mostra folga de duas ordens de grandeza sobre o limite, não o comportamento com muitos acessos simultâneos.
- **Base pequena.** Dezenas de registros por tabela. As listas são paginadas (20 por página, no máximo 100), o que limita o crescimento do tempo, mas volumes grandes não foram medidos.
- **Cadastros com poucas amostras.** Cada cadastro da estrutura acontece uma vez por execução; só o pedido e o cancelamento de reserva são repetidos (10 vezes cada).
- **Se o script parar no meio**, os registros daquela execução ficam ativos. Eles são reconhecíveis pelo nome e podem ser inativados pelas telas.
- **Fora do roteiro:** solicitação de instalação de software, edição de cadastros, "esqueci minha senha" e reitor, pró-reitorias e coordenadores. Esses fluxos têm testes automatizados próprios e foram conferidos nas telas nos cards de origem.

## Saída da última execução

```
SCEA main flow (QUA-01)  2026-10-13 21:52 -03  commit 6e08af1
Target: https://localhost  run: 1013215211

[0] The system is up
  PASS  jq is installed  [yes]
  PASS  front-end answers over HTTPS  [200]
  PASS  Mailpit inbox answers on this machine (D33)  [200]
  PASS  login of the initial administrator  [200]
  PASS  profiles of the administrator  [ADMIN]

[1] Administrator: academic structure, professors and profiles (RF004 to RF019, D25)
  PASS  there is an active shift for the course  [yes]
  PASS  registers the institution  [201]
  PASS  registers the academic center in the institution  [201]
  PASS  registers the course in the center  [201]
  PASS  registers the professor who will be the collaborator  [201]
  PASS  registers the professor who will be the user  [201]
  PASS  account without a password does not log in  [401]
  PASS  invite of qua01.colaborador reached the inbox  [yes]
  PASS  the professor defines the password with the link of the invite  [204]
  PASS  invite of qua01.usuario reached the inbox  [yes]
  PASS  the professor defines the password with the link of the invite  [204]
  PASS  administrator grants the collaborator profile  [200]

[2] Collaborator: space of the own academic center (RF023 to RF026, RN012, RN013, RN015)
  PASS  profiles of the collaborator  [COLLABORATOR USER]
  PASS  registers the laboratory  [201]
  PASS  the space is born active (RN012)  [ACTIVE]
  PASS  the space belongs to the center of the collaborator (RN013, RN015)  [1ce5ec22-ddf1-47e5-9ddf-374b98d0ed80]
  PASS  marks it as a computer lab (RN014)  [200]
  PASS  the list of the collaborator shows the new space  [1]

[3] User: looks up the spaces and asks for the reservation (RF027, RF028, RN016, RN017)
  PASS  profiles of the user  [USER]
  PASS  the catalog shows the laboratory, with no reserved period  [0]
  PASS  asks for the laboratory from 08:00 to 10:00  [201 PENDING]
  PASS  asks for an overlapping period, accepted while pending  [201 PENDING]
  PASS  end before the start is refused (RN017)  [422]
  PASS  usage date in the past is refused (RN017)  [422]
  PASS  "my requests" shows the two pending reservations  [2]

[4] Collaborator: analyses the reservations (RF030 to RF032, RN019, RN021, D36)
  PASS  the pending list of the center shows the two reservations  [2]
  PASS  approves the first reservation  [200 APPROVED]
  PASS  approving the overlapping one is refused (RN019)  [409]
  PASS  rejecting without a justification is refused (RN021)  [400]
  PASS  rejects it with a justification  [200 REJECTED]

[5] User: period unavailable, then released (RF029, RF043, RN020, RN023, RN024)
  PASS  the approved period is unavailable (RN020)  [false]
  PASS  the catalog shows the reserved period  [08:00 10:00]
  PASS  someone who is not the author cannot confirm the release (RN023)  [422]
  PASS  the author confirms the release  [200 FINISHED]
  PASS  the period is available again (RN020)  [true]
  PASS  "my requests" ends with one finished and one rejected  [FINISHED REJECTED]
  PASS  the user sees the justification of the rejection  [Horário já reservado (roteiro do QUA-01).]

[6] Each profile only reaches its own functions (RF003, RNF022)
  PASS  user on the academic structure  [403]
  PASS  user on the maintenance of spaces  [403]
  PASS  user approving a reservation  [403]
  PASS  collaborator on the academic structure  [403]
  PASS  collaborator on the audit log  [403]
  PASS  administrator on the maintenance of spaces  [403]
  PASS  administrator asking for a reservation  [403]
  PASS  the audit log has the request, the approval and the release of the reservation (RF021)  [3]

[7] Response times: 30 samples of each query, 10 of the reservation (RNF024, D42)
  PASS  user asks for and cancels a reservation: wrong answers in 20  [0]
  PASS  administrator, institutions: answers other than 200 in 30  [0]
  PASS  administrator, one institution: answers other than 200 in 30  [0]
  PASS  administrator, academic centers: answers other than 200 in 30  [0]
  PASS  administrator, courses: answers other than 200 in 30  [0]
  PASS  administrator, professors: answers other than 200 in 30  [0]
  PASS  administrator, audit log: answers other than 200 in 30  [0]
  PASS  administrator, structure report: answers other than 200 in 30  [0]
  PASS  administrator, structure report in PDF: answers other than 200 in 30  [0]
  PASS  administrator, professors report: answers other than 200 in 30  [0]
  PASS  administrator, professors report in PDF: answers other than 200 in 30  [0]
  PASS  collaborator, spaces: answers other than 200 in 30  [0]
  PASS  collaborator, one space: answers other than 200 in 30  [0]
  PASS  collaborator, pending reservations: answers other than 200 in 30  [0]
  PASS  collaborator, pending software requests: answers other than 200 in 30  [0]
  PASS  collaborator, report: answers other than 200 in 30  [0]
  PASS  collaborator, report in PDF: answers other than 200 in 30  [0]
  PASS  user, catalog of spaces: answers other than 200 in 30  [0]
  PASS  user, availability: answers other than 200 in 30  [0]
  PASS  user, my requests: answers other than 200 in 30  [0]
  PASS  user, report: answers other than 200 in 30  [0]
  PASS  user, report in PDF: answers other than 200 in 30  [0]

[8] Cleanup: deactivates what this run registered (D07, D28)
  PASS  collaborator deactivates the laboratory  [200 true]
  PASS  administrator deactivates the professor, with the reason (RN009)  [200]
  PASS  administrator deactivates the professor, with the reason (RN009)  [200]
  PASS  administrator deactivates the course  [200]
  PASS  administrator deactivates the academic center  [200]
  PASS  administrator deactivates the institution  [200]
  PASS  the deactivated professor no longer logs in  [401]

[9] Limit of 3000 ms in 95% of the requests (RNF024)
  kind   request                                           n   median      p95      max
  other  GET /audit-logs                                   1     3 ms     3 ms     3 ms
  other  GET /institutions                                 2     3 ms     3 ms     3 ms
  other  GET /spaces                                       2     3 ms     3 ms     3 ms
  other  PATCH /reservations/{id}/approve                  2     3 ms     4 ms     4 ms
  other  PATCH /reservations/{id}/reject                   1     3 ms     3 ms     3 ms
  other  PATCH /reservations/{id}/release                  1     4 ms     4 ms     4 ms
  other  POST /auth/login                                  5    57 ms    98 ms    98 ms
  other  POST /reservations                                3     4 ms     4 ms     4 ms
  query  GET /academic-centers                            30     4 ms     5 ms     5 ms
  query  GET /academic-reports/professors                 30     4 ms     4 ms     5 ms
  query  GET /academic-reports/professors.pdf             30     4 ms     5 ms     7 ms
  query  GET /academic-reports/structure                  30     4 ms     5 ms     6 ms
  query  GET /academic-reports/structure.pdf              30     5 ms     8 ms     8 ms
  query  GET /audit-logs                                  31     4 ms     5 ms     5 ms
  query  GET /computer-types                               1     4 ms     4 ms     4 ms
  query  GET /courses                                     30     4 ms     4 ms     5 ms
  query  GET /institutions                                30     3 ms     4 ms     4 ms
  query  GET /institutions/{id}                           30     3 ms     3 ms     4 ms
  query  GET /my-requests                                 32     3 ms     4 ms     4 ms
  query  GET /professors                                  30     4 ms     5 ms     6 ms
  query  GET /request-reports/collaborator                30     4 ms     4 ms     4 ms
  query  GET /request-reports/collaborator.pdf            30     5 ms     7 ms     7 ms
  query  GET /request-reports/user                        30     5 ms     5 ms     6 ms
  query  GET /request-reports/user.pdf                    30     5 ms     5 ms     6 ms
  query  GET /reservations/availability                   32     4 ms     5 ms     6 ms
  query  GET /reservations/pending                        31     3 ms     4 ms     4 ms
  query  GET /shifts                                       1     4 ms     4 ms     4 ms
  query  GET /software-requests/pending                   30     3 ms     4 ms     4 ms
  query  GET /spaces                                      31     3 ms     4 ms     4 ms
  query  GET /spaces/catalog                              32     5 ms     5 ms     5 ms
  query  GET /spaces/{id}                                 30     3 ms     3 ms     3 ms
  write  PATCH /academic-centers/{id}/deactivate           1     8 ms     8 ms     8 ms
  write  PATCH /courses/{id}/deactivate                    1     7 ms     7 ms     7 ms
  write  PATCH /institutions/{id}/deactivate               1     7 ms     7 ms     7 ms
  write  PATCH /professors/{id}/deactivate                 2     9 ms    10 ms    10 ms
  write  PATCH /reservations/{id}/approve                  1     9 ms     9 ms     9 ms
  write  PATCH /reservations/{id}/cancel                  10     8 ms     9 ms     9 ms
  write  PATCH /reservations/{id}/reject                   1     8 ms     8 ms     8 ms
  write  PATCH /reservations/{id}/release                  1     7 ms     7 ms     7 ms
  write  PATCH /spaces/{id}/deactivate                     1    10 ms    10 ms    10 ms
  write  POST /academic-centers                            1     8 ms     8 ms     8 ms
  write  POST /auth/password                               2    57 ms    57 ms    57 ms
  write  POST /courses                                     1     8 ms     8 ms     8 ms
  write  POST /institutions                                1     8 ms     8 ms     8 ms
  write  POST /professors                                  2    16 ms    17 ms    17 ms
  write  POST /reservations                               12     9 ms    11 ms    11 ms
  write  POST /spaces                                      1     8 ms     8 ms     8 ms
  write  PUT /accounts/{id}/roles/COLLABORATOR             1     7 ms     7 ms     7 ms
  write  PUT /spaces/{id}/computer-lab                     1     9 ms     9 ms     9 ms

  queries                                                641     4 ms     5 ms     8 ms
  registrations and changes                               41     8 ms    17 ms    57 ms
  every request of this run                              699     4 ms     8 ms    98 ms

  PASS  queries: 95th percentile of 641 requests  [5 ms]
  PASS  registrations and changes: 95th percentile of 41 requests  [17 ms]
  PASS  every request of this run: 95th percentile of 699 requests  [8 ms]
  PASS  slowest request of this run  [98 ms]

83 passed, 0 failed
```
