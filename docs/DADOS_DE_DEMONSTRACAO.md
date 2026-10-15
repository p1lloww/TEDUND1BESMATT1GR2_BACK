# Dados de demonstração (EST-06)

O cenário (Cenário TED v03) pede dados de teste e que **parte seja cadastrada durante a apresentação** (D06). Este documento mostra o que o seed cria e o que fica reservado para o cadastro ao vivo. O roteiro completo da apresentação está em [Roteiro da apresentação](ROTEIRO_APRESENTACAO.md) (QUA-04).

## Como carregar

O seed só roda com o perfil `demo`. Ele **não é uma migration de esquema** e a produção nunca o recebe.

```bash
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

No Windows (PowerShell): `$env:SPRING_PROFILES_ACTIVE='demo'; ./mvnw spring-boot:run`.

- O seed passa pelos mesmos services da API: regras (RN001 a RN008, nomes únicos) e auditoria valem como num cadastro feito pela tela (os eventos vão para o log de auditoria **sem usuário responsável**, porque a carga roda na subida da aplicação, sem ninguém logado; tudo o que é cadastrado pela API sai com a conta do administrador, EST-12).
- Pode rodar a cada subida: o que já existe é pulado.
- Para recomeçar a demonstração do zero, recrie o banco (o sistema não tem exclusão, D07).
- E-mails e telefones são **fictícios** (`@demo.scea.local`): o enunciado traz só os nomes.

## O que o seed cadastra

Textos exatamente como no enunciado (D06).

| IES | CAs | Cursos |
|---|---|---|
| UCSAL, Universidade Católica do Salvador | Escola de Educação (CEDU) | — |
| | Escola de Engenharias e Ciências Tecnológicas (CCET) | ES, Bacharelado em Engenharia de Software (matutino, noturno) |
| | | DIR, Direito (matutino, noturno), **vinculado ao CCET** |
| | | ADS, Tecnológico em Análise e Desenvolvimento de Sistemas (noturno) |
| | Escola de Ciências Naturais e da Saúde (CCNS) | — |
| UCB, Universidade Católica de Brasília | — | — |

Siglas dos cursos (ES, DIR, ADS) e turnos não estão no enunciado: foram escolhidos aqui.

## Contas de exemplo (QUA-04)

O seed não cria docentes nem contas: a conta do docente só ganha senha pelo link do convite (D25). Com o sistema no ar e o seed carregado, o `scripts/prepare-demo.sh` cadastra pela API dois docentes no CCET (Ana Paula Ribeiro, Colaborador e Usuário, e Bruno Carvalho Santos, Usuário), define as senhas pelo convite lido no Mailpit, cria os espaços LAB-INF1, SALA-101 e AUD-CCET e deixa solicitações pendentes para a análise ao vivo (D44). Contas, senha e comandos estão no [roteiro](ROTEIRO_APRESENTACAO.md).

## Reservado para o cadastro ao vivo

| Tipo | Itens | Ordem sugerida |
|---|---|---|
| IES | PUC-Rio (Pontifícia Universidade Católica do Rio de Janeiro), PUC-SP (Pontifícia Universidade Católica de São Paulo) | 1º |
| CAs da UCSAL | Cultura e Humanidades (CHUM), Escola de Ciências Sociais e Aplicadas (CCSA) | já pode, a UCSAL existe |
| CAs da PUC-Rio | Centro Técnico Científico (CTC), Centro de Teologia e Ciências Humanas (CTCH) | depois da PUC-Rio |
| Cursos do CTC | Ciência da Computação, Engenharia de Controle e Automação | depois do CTC |

Cada item depende do anterior (IES, depois CA, depois curso), por isso a ordem. Na apresentação, o obrigatório é PUC-Rio → CTC → Ciência da Computação, e o resto entra se houver tempo (D44). Coordenadores, reitor e pró-reitorias não são semeados: o coordenador é um docente e só pode ser indicado depois que o docente existir (D19).
