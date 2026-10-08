Documento de Requisitos — SCEA v1.2

**Documento Acadêmico de Requisitos do Sistema**

**SCEA — Sistema de Controle de Espaços Acadêmicos**

*versão 1.2*

| **Instituição** | Universidade Católica do Salvador (UCSal) |
| --- | --- |
| **Disciplina** | Arquitetura de Software |
| **Projeto** | TED — Sistema de Controle de Espaços Acadêmicos (Cenário versão 03) |
| **Versão do documento** | 1.2 |
| **Data** | Outubro de 2026 |
| **Equipe** | Robson Santos (Scrum Master), Carlos Henrique, Matheus Pombo, Caique Souza e Edson Abdon |

# 1. SCEA — Sistema de Controle de Espaços Acadêmicos - versão 1.2

Este documento tem como objetivo especificar os requisitos funcionais e não funcionais para o desenvolvimento do Sistema de Controle de Espaços Acadêmicos (SCEA), destinado a gerenciar a estrutura acadêmica de Instituições de Ensino Superior (IES), seus Centros Acadêmicos (CA), cursos e docentes, bem como o cadastro de espaços acadêmicos (laboratórios, salas e auditórios), as solicitações de reserva desses espaços e as solicitações de instalação de software em laboratórios de informática.

A solução é composta por uma aplicação Front-End, desenvolvida em Angular, responsável exclusivamente pela interação com o usuário, e por uma aplicação Back-End, desenvolvida em Java com Spring, responsável por processar todas as regras de negócio e por ser a única camada com acesso ao banco de dados PostgreSQL. A autenticação e a autorização das requisições são controladas pelo Spring Security, com dados persistidos em banco.

Os requisitos foram levantados a partir do cenário apresentado pelo demandante (professor da disciplina). Os pontos do cenário que se mostraram ambíguos ou conflitantes, bem como as interpretações adotadas pela equipe, estão registrados na Seção 6 para validação junto ao demandante.

# 2. Atores (Perfil / Papéis)

Cada perfil representa um grupo de usuários com funções específicas no sistema e concede acesso apenas às funcionalidades correspondentes. Um mesmo usuário pode acumular mais de um perfil.

| **Administrador** | Responsável por gerenciar as informações do sistema: cadastra e mantém IES, Centros Acadêmicos, cursos e docentes; atribui perfis de acesso; monitora os logs de auditoria e emite os relatórios gerais do sistema. |
| --- | --- |
| **Colaborador** | Docente coordenador de Centro Acadêmico, responsável pelo cadastramento dos espaços acadêmicos do seu CA e pela análise (aprovação ou reprovação) das solicitações de reserva de espaço e de instalação de software, além da emissão de relatórios dessas atividades. |
| **Usuário** | Docente cadastrado no sistema, responsável por registrar solicitações de reserva de espaços acadêmicos e de instalação de software, acompanhar o andamento dos seus pedidos, confirmar a liberação dos espaços após o uso e emitir relatórios das suas solicitações. |

# 3. Requisitos Funcionais (RF)

## 3.1 Acesso e Perfis (todos os atores)

| **Id** | **RF001** |
| --- | --- |
| **Descrição** | O sistema deve permitir a autenticação dos usuários mediante login e senha, liberando acesso somente às funcionalidades correspondentes aos perfis atribuídos ao usuário autenticado. |
| **Prioridade** | **Alta** |

| **Id** | **RF002** |
| --- | --- |
| **Descrição** | O sistema deve permitir que um mesmo usuário possua mais de um perfil de acesso (Administrador, Colaborador e/ou Usuário), disponibilizando o conjunto combinado das funcionalidades de todos os perfis que ele acumula. |
| **Prioridade** | **Alta** |

| **Id** | **RF003** |
| --- | --- |
| **Descrição** | O sistema deve permitir que o usuário encerre sua sessão (logout) e encerrar automaticamente as sessões expiradas. |
| **Prioridade** | **Média** |

| **Id** | **RF048** |
| --- | --- |
| **Descrição** | O sistema deve permitir que o docente defina a própria senha de acesso por meio de um link enviado ao seu e-mail de contato, de uso único e com prazo de validade. A conta sem senha definida não pode se autenticar. |
| **Prioridade** | **Alta** |

| **Id** | **RF050** |
| --- | --- |
| **Descrição** | O sistema deve permitir que o usuário solicite a redefinição da própria senha informando o e-mail de login, recebendo no e-mail um link de redefinição. A resposta deve ser a mesma exista ou não conta para o e-mail informado. |
| **Prioridade** | **Média** |

## 3.2 Administrador — Instituição de Ensino Superior (IES)

| **Id** | **RF004** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador cadastrar uma IES, informando sigla, nome, e-mail central, telefone central, data de cadastramento e status. |
| **Prioridade** | **Alta** |

| **Id** | **RF005** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador registrar a identificação do reitor da IES. |
| **Prioridade** | **Alta** |

| **Id** | **RF006** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador cadastrar as pró-reitorias da IES, com a identificação da respectiva nomeação (pró-reitor responsável) de cada uma. |
| **Prioridade** | **Média** |

| **Id** | **RF007** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador editar os dados da IES, incluindo o reitor e as pró-reitorias cadastradas. |
| **Prioridade** | **Alta** |

| **Id** | **RF008** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador inativar o cadastro de uma IES. |
| **Prioridade** | **Alta** |

## 3.3 Administrador — Centros Acadêmicos (CA)

| **Id** | **RF009** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador cadastrar um Centro Acadêmico, informando nome, e-mail central, telefone central, IES à qual está vinculado, data de cadastramento e status, e registrar a identificação do coordenador, no cadastro ou posteriormente, quando o docente coordenador já estiver cadastrado. |
| **Prioridade** | **Alta** |

| **Id** | **RF010** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador editar os dados de um Centro Acadêmico. |
| **Prioridade** | **Alta** |

| **Id** | **RF011** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador inativar o cadastro de um Centro Acadêmico, conforme decisão da IES. |
| **Prioridade** | **Alta** |

## 3.4 Administrador — Cursos

| **Id** | **RF012** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador cadastrar um curso, informando sigla, descrição, CA ao qual pertence, turnos ofertados, data de cadastramento e status, e registrar o coordenador do curso, no cadastro ou posteriormente, quando o docente coordenador já estiver cadastrado. |
| **Prioridade** | **Alta** |

| **Id** | **RF013** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador editar os dados de um curso. |
| **Prioridade** | **Alta** |

| **Id** | **RF014** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador inativar o cadastro de um curso quando este deixar de ser ofertado, conforme decisão da IES. |
| **Prioridade** | **Alta** |

## 3.5 Administrador — Docentes e Perfis de Acesso

| **Id** | **RF015** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador cadastrar um docente, informando número de registro (matrícula), nome completo, e-mail de contato, telefone de contato, CA ao qual está vinculado, data de cadastramento e status. Ao concluir o cadastro, o sistema deve criar a conta de acesso do docente, com o e-mail de contato como login, o perfil Usuário e sem senha, e enviar ao e-mail de contato um convite com link para a definição da senha. |
| **Prioridade** | **Alta** |

| **Id** | **RF016** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador editar os dados de um docente. A alteração do e-mail de contato deve atualizar, na mesma operação, o login da conta de acesso do docente; se houver convite pendente, ele deve ser invalidado e um novo convite enviado ao novo e-mail. |
| **Prioridade** | **Alta** |

| **Id** | **RF017** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador inativar o cadastro de um docente, registrando no histórico associado a ação que justifica a inatividade (afastamento, desligamento, suspensão contratual, entre outras). A inativação bloqueia o acesso do docente ao sistema. |
| **Prioridade** | **Alta** |

| **Id** | **RF018** |
| --- | --- |
| **Descrição** | O sistema deve exibir ao administrador o histórico de alterações de situação de cada docente, com a data, o motivo e o administrador responsável por cada registro. |
| **Prioridade** | **Média** |

| **Id** | **RF019** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador atribuir e revogar os perfis de acesso (Administrador, Colaborador e Usuário) das contas de usuário. |
| **Prioridade** | **Alta** |

| **Id** | **RF049** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador reenviar o convite de definição de senha a um docente que ainda não a definiu e enviar um link de redefinição de senha a um docente ativo, sem que o administrador tenha acesso à senha. |
| **Prioridade** | **Média** |

| **Id** | **RF020** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador consultar e listar IES, Centros Acadêmicos, cursos e docentes, com filtros por nome, sigla, vínculo e status. |
| **Prioridade** | **Média** |

## 3.6 Administrador — Auditoria e Relatórios

| **Id** | **RF021** |
| --- | --- |
| **Descrição** | O sistema deve registrar automaticamente, em log de auditoria, toda operação de autenticação, inclusão, alteração, inativação, aprovação e reprovação, contendo o usuário responsável, data e hora, tipo de operação, entidade afetada e os valores anteriores e novos. |
| **Prioridade** | **Alta** |

| **Id** | **RF022** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador consultar os logs de auditoria, com filtros por período, usuário, tipo de operação e entidade. |
| **Prioridade** | **Alta** |

| **Id** | **RF023** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador emitir um relatório completo da estrutura acadêmica cadastrada, contendo as IES, os Centros Acadêmicos e os cursos com as respectivas vinculações. |
| **Prioridade** | **Alta** |

| **Id** | **RF024** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao administrador emitir um relatório do cadastro docente, contendo as respectivas vinculações de cada docente ao seu CA. |
| **Prioridade** | **Alta** |

## 3.7 Colaborador — Espaços Acadêmicos

| **Id** | **RF025** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador cadastrar um espaço acadêmico, informando sigla, nome, tipo do espaço, descrição complementar, capacidade máxima suportada (quantidade de pessoas), localização, CA ao qual está vinculado, data do cadastro e status. |
| **Prioridade** | **Alta** |

| **Id** | **RF026** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador registrar, para os laboratórios de informática, o tipo dos computadores disponíveis no espaço. |
| **Prioridade** | **Alta** |

| **Id** | **RF027** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador registrar os softwares instalados nos computadores de um laboratório de informática, informando nome do software, URL de acesso ao download de instalação, tipo do software (Proprietário ou Software Livre), objetivo do seu uso e lista de disciplinas que o utilizarão. |
| **Prioridade** | **Alta** |

| **Id** | **RF028** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador editar os dados de um espaço acadêmico, incluindo computadores e softwares registrados. |
| **Prioridade** | **Alta** |

| **Id** | **RF029** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador inativar o cadastro de um espaço acadêmico, informando o motivo que inviabiliza seu uso (manutenção, desativação, entre outros). |
| **Prioridade** | **Alta** |

## 3.8 Colaborador — Análise de Solicitações

| **Id** | **RF030** |
| --- | --- |
| **Descrição** | O sistema deve exibir ao colaborador a lista de solicitações de reserva pendentes referentes aos espaços acadêmicos sob sua gestão. |
| **Prioridade** | **Alta** |

| **Id** | **RF031** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador aprovar uma solicitação de reserva de espaço, efetivando a reserva somente após a verificação de inexistência de conflito de horário. |
| **Prioridade** | **Alta** |

| **Id** | **RF032** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador reprovar uma solicitação de reserva de espaço, registrando a respectiva justificativa. |
| **Prioridade** | **Alta** |

| **Id** | **RF033** |
| --- | --- |
| **Descrição** | O sistema deve exibir ao colaborador a lista de solicitações de instalação de software pendentes referentes aos laboratórios sob sua gestão. |
| **Prioridade** | **Alta** |

| **Id** | **RF034** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador aprovar uma solicitação de instalação de software, encaminhando-a para a etapa de instalação. |
| **Prioridade** | **Alta** |

| **Id** | **RF035** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador reprovar uma solicitação de instalação de software, registrando a respectiva justificativa. |
| **Prioridade** | **Alta** |

| **Id** | **RF036** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador registrar a conclusão da instalação de um software aprovado, incluindo-o automaticamente na lista de softwares instalados do laboratório. |
| **Prioridade** | **Média** |

## 3.9 Colaborador — Relatórios

| **Id** | **RF037** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao colaborador emitir um relatório com todas as informações cadastradas referentes aos espaços acadêmicos e às solicitações aprovadas e reprovadas (com as respectivas justificativas), com filtro por período. |
| **Prioridade** | **Alta** |

## 3.10 Usuário — Solicitações de Espaços

| **Id** | **RF038** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário consultar os espaços acadêmicos ativos da IES à qual pertence o seu CA, exibindo tipo, capacidade, localização, recursos disponíveis e os períodos já reservados. |
| **Prioridade** | **Média** |

| **Id** | **RF039** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário cadastrar uma solicitação de reserva de espaço acadêmico, informando o espaço solicitado, a data de uso, a hora inicial e a hora final de utilização, e preencher automaticamente a identificação e o nome do solicitante, o CA (Escola) ao qual pertence e a data da solicitação. |
| **Prioridade** | **Alta** |

| **Id** | **RF040** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário editar uma solicitação de reserva de sua autoria. |
| **Prioridade** | **Média** |

| **Id** | **RF041** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário inativar (cancelar) uma solicitação de reserva de sua autoria. |
| **Prioridade** | **Média** |

| **Id** | **RF042** |
| --- | --- |
| **Descrição** | O sistema deve exibir ao usuário a lista das suas solicitações (de espaço e de software), com o status atual e, quando houver, a justificativa de reprovação. |
| **Prioridade** | **Alta** |

| **Id** | **RF043** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário confirmar a liberação do espaço acadêmico ao término do seu uso. |
| **Prioridade** | **Alta** |

## 3.11 Usuário — Solicitações de Instalação de Software

| **Id** | **RF044** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário cadastrar uma solicitação de instalação de software para um laboratório de informática, informando a identificação do espaço acadêmico, os softwares a serem instalados, a URL de acesso ao download de instalação, o tipo do software (Proprietário ou Software Livre) e o objetivo do seu uso. |
| **Prioridade** | **Alta** |

| **Id** | **RF045** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário editar uma solicitação de instalação de software de sua autoria. |
| **Prioridade** | **Média** |

| **Id** | **RF046** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário inativar (cancelar) uma solicitação de instalação de software de sua autoria. |
| **Prioridade** | **Média** |

## 3.12 Usuário — Relatórios

| **Id** | **RF047** |
| --- | --- |
| **Descrição** | O sistema deve permitir ao usuário emitir um relatório das suas solicitações de espaço e de instalação de software, com os respectivos status e justificativas, com filtro por período. |
| **Prioridade** | **Média** |

# 4. Requisitos Não Funcionais (RNF)

Esta seção descreve as características de qualidade e as restrições que o sistema deve incorporar, conforme o cenário apresentado.

## 4.1 Usabilidade (UX/UI)

| **Id** | **RNF001** |
| --- | --- |
| **Descrição** | O sistema deve apresentar interface web responsiva, adaptando-se a telas de computadores, tablets e smartphones. |
| **Prioridade** | **Média** |

| **Id** | **RNF002** |
| --- | --- |
| **Descrição** | O sistema deve exibir menus e funcionalidades de acordo com os perfis do usuário autenticado, ocultando as opções às quais ele não tem acesso. |
| **Prioridade** | **Alta** |

| **Id** | **RNF003** |
| --- | --- |
| **Descrição** | O sistema deve sinalizar os campos obrigatórios e exibir mensagens de validação, erro e sucesso claras, em língua portuguesa, junto ao campo ou à ação correspondente. |
| **Prioridade** | **Alta** |

| **Id** | **RNF004** |
| --- | --- |
| **Descrição** | O sistema deve solicitar confirmação do usuário antes de executar ações de impacto, como inativar cadastros, aprovar, reprovar ou cancelar solicitações. |
| **Prioridade** | **Média** |

| **Id** | **RNF005** |
| --- | --- |
| **Descrição** | O sistema deve utilizar o padrão brasileiro de exibição de datas (dd/mm/aaaa), horários (formato 24 horas) e telefones. |
| **Prioridade** | **Média** |

| **Id** | **RNF006** |
| --- | --- |
| **Descrição** | O sistema deve exibir os relatórios em tela e permitir sua exportação em formato PDF. |
| **Prioridade** | **Média** |

## 4.2 Segurança

| **Id** | **RNF007** |
| --- | --- |
| **Descrição** | O sistema deve controlar a autenticação e a autorização de todas as requisições recebidas pelo Back-End utilizando obrigatoriamente o Spring Security. |
| **Prioridade** | **Alta** |

| **Id** | **RNF008** |
| --- | --- |
| **Descrição** | O sistema deve persistir usuários, credenciais e perfis de acesso no banco de dados PostgreSQL, sendo vedada a utilização de armazenamento em memória para o Spring Security. |
| **Prioridade** | **Alta** |

| **Id** | **RNF009** |
| --- | --- |
| **Descrição** | O sistema deve armazenar as senhas dos usuários exclusivamente na forma de hash com algoritmo seguro (por exemplo, BCrypt), nunca em texto puro. |
| **Prioridade** | **Alta** |

| **Id** | **RNF010** |
| --- | --- |
| **Descrição** | O sistema deve validar a autorização por perfil em cada endpoint do Back-End, independentemente do que é exibido no Front-End, recusando requisições sem permissão. |
| **Prioridade** | **Alta** |

| **Id** | **RNF011** |
| --- | --- |
| **Descrição** | O sistema deve aceitar no Back-End somente requisições originadas da aplicação Front-End, restringindo a política de CORS à origem do Front-End e exigindo token de autenticação válido; qualquer outra requisição deve ser barrada e descartada. |
| **Prioridade** | **Alta** |

| **Id** | **RNF012** |
| --- | --- |
| **Descrição** | O sistema deve restringir o acesso ao banco de dados exclusivamente ao Back-End, utilizando credencial dedicada e sem exposição do banco a acessos externos. |
| **Prioridade** | **Alta** |

| **Id** | **RNF013** |
| --- | --- |
| **Descrição** | O sistema deve realizar toda a comunicação entre usuário, Front-End e Back-End por meio de protocolo seguro (HTTPS). |
| **Prioridade** | **Alta** |

| **Id** | **RNF014** |
| --- | --- |
| **Descrição** | O sistema deve expirar sessões e tokens de autenticação após período definido, exigindo nova autenticação do usuário. |
| **Prioridade** | **Média** |

| **Id** | **RNF015** |
| --- | --- |
| **Descrição** | O sistema deve validar e sanitizar todas as entradas de dados no Back-End e utilizar consultas parametrizadas, prevenindo ataques como SQL Injection e XSS. |
| **Prioridade** | **Alta** |

| **Id** | **RNF016** |
| --- | --- |
| **Descrição** | O sistema deve impedir que os registros de log de auditoria sejam alterados ou excluídos por qualquer perfil por meio da aplicação. |
| **Prioridade** | **Alta** |

| **Id** | **RNF017** |
| --- | --- |
| **Descrição** | O sistema deve tratar os dados pessoais de docentes e usuários em conformidade com a LGPD (Lei nº 13.709/2018), exibindo-os apenas aos perfis autorizados. |
| **Prioridade** | **Média** |

## 4.3 Restrições Tecnológicas e Arquiteturais

| **Id** | **RNF018** |
| --- | --- |
| **Descrição** | O sistema deve ter a aplicação Front-End desenvolvida exclusivamente com a tecnologia Angular, sendo esta a única aplicação a interagir com o usuário. |
| **Prioridade** | **Alta** |

| **Id** | **RNF019** |
| --- | --- |
| **Descrição** | O sistema deve ter a aplicação Back-End desenvolvida exclusivamente com a linguagem Java e o framework Spring, respondendo exclusivamente às requisições do Front-End. |
| **Prioridade** | **Alta** |

| **Id** | **RNF020** |
| --- | --- |
| **Descrição** | O sistema deve utilizar exclusivamente o SGBD PostgreSQL para armazenamento dos dados, respondendo apenas às requisições do Back-End. |
| **Prioridade** | **Alta** |

| **Id** | **RNF021** |
| --- | --- |
| **Descrição** | O sistema deve realizar a comunicação entre Front-End e Back-End por meio de API REST, com troca de dados no formato JSON. |
| **Prioridade** | **Alta** |

| **Id** | **RNF022** |
| --- | --- |
| **Descrição** | O sistema deve processar todas as regras de negócio e validações no Back-End, cabendo ao Front-End apenas a apresentação e a coleta das informações. |
| **Prioridade** | **Alta** |

| **Id** | **RNF023** |
| --- | --- |
| **Descrição** | O sistema deve ter seu código-fonte versionado em dois repositórios privados no GitHub do grupo, um para o Back-End e outro para o Front-End, nomeados conforme o padrão definido pelo professor (TEDUND1BESMATT1GR2_BACK e TEDUND1BESMATT1GR2_FRONT), com acesso concedido aos integrantes da equipe e ao professor (usuário fcatv). |
| **Prioridade** | **Alta** |

## 4.4 Desempenho e Confiabilidade

| **Id** | **RNF024** |
| --- | --- |
| **Descrição** | O sistema deve responder às operações de consulta e cadastro em até 3 segundos em 95% das requisições, em condições normais de uso. |
| **Prioridade** | **Média** |

| **Id** | **RNF025** |
| --- | --- |
| **Descrição** | O sistema deve aplicar controle transacional e de concorrência na aprovação de reservas, impedindo que aprovações simultâneas resultem em períodos sobrepostos para o mesmo espaço. |
| **Prioridade** | **Alta** |

| **Id** | **RNF026** |
| --- | --- |
| **Descrição** | O sistema deve garantir a integridade referencial dos dados por meio de chaves estrangeiras e restrições definidas no banco de dados. |
| **Prioridade** | **Alta** |

## 4.5 Manutenibilidade

| **Id** | **RNF027** |
| --- | --- |
| **Descrição** | O sistema deve ter o Back-End organizado em camadas (controle, serviço e persistência), com separação clara de responsabilidades. |
| **Prioridade** | **Média** |

| **Id** | **RNF028** |
| --- | --- |
| **Descrição** | O sistema deve disponibilizar a documentação dos endpoints da API do Back-End no padrão OpenAPI (Swagger). |
| **Prioridade** | **Baixa** |

| **Id** | **RNF029** |
| --- | --- |
| **Descrição** | O sistema deve enviar os e-mails de convite e de redefinição de senha por meio de servidor SMTP configurado por variáveis de ambiente, sem credenciais no código-fonte, utilizando em desenvolvimento e demonstração um servidor local que não entrega mensagens para fora. |
| **Prioridade** | **Média** |

# 5. Regras de Negócio (RN)

As regras abaixo descrevem a lógica que deve ser respeitada na execução dos casos de uso, com a indicação dos requisitos funcionais relacionados.

| **Id** | **RN001** |
| --- | --- |
| **Descrição** | Cada IES deve possuir um único reitor vigente. Ao registrar um novo reitor, o anterior deve ser mantido apenas no histórico. |
| **Relacionado ao Requisito** | RF005, RF007 |

| **Id** | **RN002** |
| --- | --- |
| **Descrição** | Cada pró-reitoria deve possuir uma única nomeação (pró-reitor) vigente. |
| **Relacionado ao Requisito** | RF006, RF007 |

| **Id** | **RN003** |
| --- | --- |
| **Descrição** | Todo Centro Acadêmico deve estar obrigatoriamente vinculado a uma única IES. |
| **Relacionado ao Requisito** | RF009, RF010 |

| **Id** | **RN004** |
| --- | --- |
| **Descrição** | Cada Centro Acadêmico deve possuir no máximo um coordenador vigente, que pode ser definido após o cadastro do CA. |
| **Relacionado ao Requisito** | RF009, RF010 |

| **Id** | **RN005** |
| --- | --- |
| **Descrição** | Todo curso deve estar obrigatoriamente vinculado a um único Centro Acadêmico. |
| **Relacionado ao Requisito** | RF012, RF013 |

| **Id** | **RN006** |
| --- | --- |
| **Descrição** | Todo docente deve estar obrigatoriamente vinculado a um único Centro Acadêmico. |
| **Relacionado ao Requisito** | RF015, RF016 |

| **Id** | **RN007** |
| --- | --- |
| **Descrição** | Os cadastros de IES, Centro Acadêmico, curso, docente e espaço acadêmico que possuam histórico vinculado não podem ser excluídos, sendo permitida apenas a sua inativação. |
| **Relacionado ao Requisito** | RF008, RF011, RF014, RF017, RF029 |

| **Id** | **RN008** |
| --- | --- |
| **Descrição** | Um cadastro inativo não pode receber novos vínculos. Exemplos: uma IES inativa não recebe novos CAs; um CA inativo não recebe novos cursos, docentes ou espaços acadêmicos. |
| **Relacionado ao Requisito** | RF009, RF012, RF015, RF025 |

| **Id** | **RN009** |
| --- | --- |
| **Descrição** | A inativação de um docente exige o registro obrigatório do motivo (afastamento, desligamento, suspensão contratual etc.) no histórico, com data e administrador responsável. |
| **Relacionado ao Requisito** | RF017, RF018 |

| **Id** | **RN010** |
| --- | --- |
| **Descrição** | Todo relatório emitido pelo administrador deve conter a identificação do administrador responsável e a data e hora de emissão. |
| **Relacionado ao Requisito** | RF023, RF024 |

| **Id** | **RN011** |
| --- | --- |
| **Descrição** | O espaço acadêmico deve ser obrigatoriamente de um dos seguintes tipos: laboratório, sala ou auditório. |
| **Relacionado ao Requisito** | RF025 |

| **Id** | **RN012** |
| --- | --- |
| **Descrição** | O espaço acadêmico, ao ser cadastrado, deve receber automaticamente o status "disponível". |
| **Relacionado ao Requisito** | RF025 |

| **Id** | **RN013** |
| --- | --- |
| **Descrição** | Todo espaço acadêmico deve estar obrigatoriamente vinculado a um Centro Acadêmico. |
| **Relacionado ao Requisito** | RF025, RF028 |

| **Id** | **RN014** |
| --- | --- |
| **Descrição** | Os laboratórios de informática devem ter informados o tipo dos computadores e os softwares instalados, e todo software deve ser classificado como Proprietário ou Software Livre. |
| **Relacionado ao Requisito** | RF026, RF027, RF044 |

| **Id** | **RN015** |
| --- | --- |
| **Descrição** | O colaborador somente pode cadastrar e manter espaços acadêmicos e analisar solicitações referentes aos espaços do Centro Acadêmico ao qual está vinculado. |
| **Relacionado ao Requisito** | RF025 a RF037 |

| **Id** | **RN016** |
| --- | --- |
| **Descrição** | Cada solicitação de reserva deve referir-se a um único espaço acadêmico. Caso o usuário precise de três espaços, deverá registrar três solicitações separadas. |
| **Relacionado ao Requisito** | RF039 |

| **Id** | **RN017** |
| --- | --- |
| **Descrição** | Na solicitação de reserva, a hora final deve ser posterior à hora inicial e a data de uso não pode ser anterior à data da solicitação. |
| **Relacionado ao Requisito** | RF039, RF040 |

| **Id** | **RN018** |
| --- | --- |
| **Descrição** | Apenas espaços acadêmicos ativos e com status "disponível" para o período solicitado podem ter uma solicitação de reserva aprovada. Espaços inativos não podem receber solicitações. |
| **Relacionado ao Requisito** | RF031, RF039 |

| **Id** | **RN019** |
| --- | --- |
| **Descrição** | Não pode existir sobreposição, total ou parcial, entre reservas aprovadas de um mesmo espaço na mesma data. Exemplo: a reserva aprovada para 13/03/2026, das 07:00 às 09:30, bloqueia qualquer outro pedido para esse espaço nesse dia cujo intervalo intercepte esse horário (como 09:00 às 10:00). Intervalos que apenas se encostam, como 07:00 às 09:30 e 09:30 às 11:00, não constituem sobreposição. |
| **Relacionado ao Requisito** | RF031 |

| **Id** | **RN020** |
| --- | --- |
| **Descrição** | Após a aprovação da solicitação, o espaço acadêmico deve ser considerado "indisponível" no período reservado. A disponibilidade é calculada a partir das reservas aprovadas ativas e não é um atributo único do espaço, de modo que o espaço permanece disponível nas demais datas e horários. Quando o usuário confirmar a liberação, a reserva é encerrada e o período retorna automaticamente para "disponível". |
| **Relacionado ao Requisito** | RF031, RF043 |

| **Id** | **RN021** |
| --- | --- |
| **Descrição** | A reprovação de qualquer solicitação (reserva de espaço ou instalação de software) exige o registro obrigatório de justificativa. |
| **Relacionado ao Requisito** | RF032, RF035 |

| **Id** | **RN022** |
| --- | --- |
| **Descrição** | Uma solicitação somente pode ser editada ou cancelada pelo seu autor enquanto estiver com status "Pendente". |
| **Relacionado ao Requisito** | RF040, RF041, RF045, RF046 |

| **Id** | **RN023** |
| --- | --- |
| **Descrição** | Somente o autor de uma solicitação de reserva aprovada pode confirmar a liberação do espaço correspondente. |
| **Relacionado ao Requisito** | RF043 |

| **Id** | **RN024** |
| --- | --- |
| **Descrição** | A solicitação de reserva deve seguir o ciclo de status: Pendente → Aprovada, Reprovada ou Cancelada; Aprovada → Finalizada (após a confirmação de liberação). A solicitação de instalação de software deve seguir o ciclo: Pendente → Aprovada, Reprovada ou Cancelada; Aprovada → Instalada. |
| **Relacionado ao Requisito** | RF031, RF032, RF034, RF035, RF036, RF041, RF043, RF046 |

| **Id** | **RN025** |
| --- | --- |
| **Descrição** | A solicitação de instalação de software somente pode ser registrada para laboratórios de informática ativos. |
| **Relacionado ao Requisito** | RF044 |

| **Id** | **RN026** |
| --- | --- |
| **Descrição** | A senha é definida apenas pelo próprio usuário, por link enviado ao seu e-mail, e nunca é exibida a outro usuário nem enviada por e-mail. O link contém um token aleatório de uso único, válido por 48 horas no convite e por 1 hora na redefinição, armazenado apenas na forma de hash. Um novo link para a mesma conta invalida os anteriores ainda não utilizados. |
| **Relacionado ao Requisito** | RF015, RF016, RF048, RF049, RF050 |

| **Id** | **RN027** |
| --- | --- |
| **Descrição** | O login da conta de acesso é o e-mail de contato do docente, que deve ser único entre as contas, sem diferenciar maiúsculas de minúsculas. A alteração do e-mail do docente atualiza o login e deve ser recusada se o novo e-mail já estiver em uso por outra conta. |
| **Relacionado ao Requisito** | RF001, RF015, RF016 |

| **Id** | **RN028** |
| --- | --- |
| **Descrição** | Docente inativo não pode se autenticar no sistema. |
| **Relacionado ao Requisito** | RF001, RF017 |

| **Id** | **RN029** |
| --- | --- |
| **Descrição** | O convite é enviado somente após a conclusão do cadastro do docente. A falha no envio não desfaz o cadastro: o administrador é avisado e pode reenviar o convite. Docente inativo não recebe convite nem link de redefinição. |
| **Relacionado ao Requisito** | RF015, RF049, RF050 |

| **Id** | **RN030** |
| --- | --- |
| **Descrição** | O usuário somente pode consultar e solicitar (reserva de espaço e instalação de software) espaços acadêmicos pertencentes à mesma IES do CA ao qual o seu docente está vinculado. Conta sem docente vinculado não registra solicitações. |
| **Relacionado ao Requisito** | RF038, RF039, RF040, RF044, RF045 |

# 6. Pontos para Esclarecimento com o Demandante

Conforme orientação do cenário, a equipe identificou os pontos abaixo como ambíguos ou potencialmente conflitantes. Até a validação pelo demandante, foram adotadas as interpretações indicadas, que já estão refletidas nos requisitos e regras deste documento.

| **Nº** | **Ponto identificado** | **Interpretação adotada** |
| --- | --- | --- |
| **1** | O cenário determina que o status do espaço passe a "indisponível" após a aprovação e que apenas espaços "disponíveis" possam ser aprovados. Lido de forma literal, uma única reserva bloquearia o espaço para qualquer outro dia ou horário, o que conflita com o exemplo de bloqueio apenas do intervalo reservado. | A disponibilidade é avaliada por período (data e horário). O status "indisponível" vale para o período reservado, e o conflito é verificado apenas quando há sobreposição de horário (RN019 e RN020). A disponibilidade é calculada a partir das reservas aprovadas ativas, e não mantida como atributo único do espaço. |
| **2** | O perfil Colaborador é descrito como "Docentes Coordenadores de CA", mas o item 3.1 fala em cadastrar docentes com perfil colaborador "que tenham monitoria para gerenciar". | Colaborador é o docente coordenador do CA, que gerencia os espaços desse CA (RN015). O termo "monitoria" foi entendido como a gestão dos espaços. |
| **3** | Na solicitação de espaço (item 10.1), pede-se "a identificação do colaborador que solicita o espaço", porém quem solicita é o perfil Usuário. | O solicitante é o usuário autenticado, cujos dados são preenchidos automaticamente (RF039). |
| **4** | O relatório do perfil Usuário (item 12.1) repete o texto do relatório do Colaborador. | O usuário emite relatório apenas das suas próprias solicitações (RF047). |
| **5** | O cenário menciona "1 coordenador por Escola" ao tratar dos Centros Acadêmicos. | Os termos "Escola" e "Centro Acadêmico" foram tratados como equivalentes (RN004). |
| **6** | Não estão detalhados os dados das pró-reitorias, os valores possíveis de turnos dos cursos nem o tipo de informação sobre os computadores dos laboratórios. | Pró-reitoria com nome e pró-reitor nomeado; turnos e tipo de computador como listas configuráveis. |
| **7** | Não está definido o que ocorre com reservas futuras já aprovadas quando um espaço é inativado (por exemplo, por manutenção). | O sistema alerta o colaborador sobre as reservas afetadas e exige confirmação antes da inativação. |
| **8** | O cenário proíbe a exclusão de cadastros com histórico, mas não informa se a exclusão é permitida quando não há histórico. | Nenhuma funcionalidade de exclusão foi especificada; apenas a inativação (RN007). |
| **9** | Após a aprovação da instalação de software, o cenário diz que "o fluxo segue para efetuar a instalação", sem definir quem registra a conclusão. | O colaborador registra a conclusão, e o software é incluído no inventário do laboratório (RF036). |
| **10** | O cenário não define como um docente passa a ter os perfis Usuário e Colaborador, nem se reitor e pró-reitores são usuários do sistema. | O administrador cadastra o docente (RF015) e atribui os perfis de acesso (RF019): todo docente ativo possui o perfil Usuário, e os docentes coordenadores de CA recebem também o perfil Colaborador. Reitor e pró-reitores são informações cadastrais da IES (RF005 e RF006), sem acesso ao sistema por essa condição. |
| **11** | O cenário não define se a solicitação de instalação de software depende de uma reserva aprovada para o laboratório. | As solicitações são independentes, cada uma com seu próprio ciclo de aprovação (RN024). A solicitação de software exige apenas que o espaço seja um laboratório de informática ativo (RN025). |
| **12** | O cenário exige autenticação por login e senha, mas não define como o docente recebe suas credenciais de acesso. | Ao cadastrar o docente, o sistema cria a conta de acesso com o e-mail de contato como login, sem senha, e envia ao docente um convite por e-mail com link para que ele mesmo defina a senha. O administrador pode reenviar o convite ou enviar um link de redefinição, e o próprio usuário pode pedir a redefinição ("esqueci minha senha"). Ninguém além do usuário conhece a senha. Docente inativo não acessa o sistema. O administrador inicial é criado na instalação do sistema, sem vínculo com docente (RF015, RF016, RF017, RF048, RF049, RF050, RN026 a RN029, RNF029). |
| **13** | O CA exige a identificação do coordenador, o coordenador é um docente e todo docente deve estar vinculado a um CA. Assim, o primeiro CA não poderia ser cadastrado com coordenador. O mesmo ocorre com o coordenador do curso. | O coordenador do CA e o do curso podem ser definidos após o cadastro, quando o docente coordenador já estiver cadastrado, mantendo no máximo um coordenador vigente (RF009, RF012, RN004). |
| **14** | O cenário cadastra várias IES no mesmo sistema, mas não define se o docente de uma IES pode consultar e solicitar espaços de outra. | O usuário consulta e solicita apenas espaços da IES do seu CA. O administrador continua gerenciando todas as IES, e o colaborador, apenas o seu CA (RF038, RN015, RN030). |

Página  de