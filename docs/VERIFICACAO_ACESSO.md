# Verificação das restrições de acesso (QUA-02)

Evidência, para a apresentação, de que o sistema cumpre as três restrições de acesso do Documento de Requisitos. Tudo aqui foi medido no **modo entrega** (`docker compose -f docker-compose.yml`, D22) pelo script [`scripts/verify-access.sh`](../scripts/verify-access.sh), que qualquer pessoa do grupo pode rodar de novo.

| Requisito | O que exige | Como o sistema cumpre | Resultado |
|---|---|---|---|
| **RNF011** | O back-end só aceita requisições do front-end: CORS restrito e token válido | CORS aceita só a origem do front e toda rota exige JWT (IDA-03); o back-end não publica porta e só o proxy o alcança (D23) | ✅ blocos 2 e 3 |
| **RNF012** | O banco só é acessado pelo back-end, com credencial dedicada e sem exposição externa | Banco só na rede `internal`, sem porta publicada; o back-end conecta como `scea_app`, que não é superusuário (GES-04) | ✅ bloco 4 |
| **RNF013** | Toda a comunicação entre usuário, front-end e back-end em HTTPS | Proxy Nginx como única entrada: a porta 80 só redireciona, a 443 atende com TLS 1.2/1.3 (GES-09, D23) | ✅ bloco 1 |

**Última execução:** 11/10/2026, 21:22 (BRT), sobre o commit `01b7c52` da `main`: **43 checagens, 0 falhas**.

## As barreiras

```
                          ┌──────────── máquina da demonstração ────────────────────────────┐
navegador ──http :80────▶ │ proxy ──▶ 301 para https                              [bloco 1] │
navegador ──https :443──▶ │ proxy (Nginx, TLS 1.2/1.3)                            [bloco 1] │
                          │   ├─▶ /        → arquivos do Angular                            │
                          │   └─▶ /api/**  ──rede app──▶ backend                  [bloco 3] │
                          │                               ├─ CORS: só a origem do front     │
                          │                               ├─ sem token válido → 401         │
                          │                               │                       [bloco 2] │
                          │                               ├──rede internal──▶ db  [bloco 4] │
                          │                               └──rede mail──────▶ mailpit       │
outra máquina ──:8080──✖  │  o back-end não publica porta                         [bloco 3] │
outra máquina ──:5432──✖  │  o banco não publica porta                            [bloco 4] │
                          │  backend ──✖──▶ internet (redes internas)             [bloco 5] │
                          └─────────────────────────────────────────────────────────────────┘
```

| Bloco | Barreira | O que o script confere |
|---|---|---|
| 0 | É mesmo o modo entrega (D22) | Os quatro serviços no ar; cada um só nas redes previstas; back-end com o perfil `prod` |
| 1 | HTTPS (RNF013) | `http://` redireciona (301) para `https://`, inclusive chamadas à API; `https://` responde 200; TLS 1.2 e 1.3 aceitos e só eles habilitados no Nginx |
| 2 | Só o front-end, com token (RNF011) | Sem token e com token forjado: 401. Outra origem: preflight 403, sem `Access-Control-Allow-Origin`, e 403 mesmo com token válido. Origem do front: 200. Swagger e OpenAPI: 404 |
| 3 | Back-end fora de alcance (RNF011, D23) | O back-end não publica porta e `localhost:8080` recusa; o proxy publica só a 80 e a 443; a caixa do Mailpit só em `127.0.0.1` (D33); um container na rede `edge` não alcança o back-end |
| 4 | Banco só para o back-end (RNF012) | O banco não publica porta e `localhost:5432` recusa; nem o proxy nem um container na rede `edge` o alcançam; senha errada é recusada; a única conta conectada pela rede é `scea_app`, que não é superusuário nem cria papéis ou bancos |
| 5 | Back-end sem saída para a internet (D23, D25) | Do container do back-end, `1.1.1.1:443` não responde |

Os blocos 3, 4 e 5 têm checagens de **controle** (o proxy alcança o back-end, a rede do back-end alcança o banco, o proxy alcança a internet). Elas mostram que o "não alcança" vem da barreira, e não de uma ferramenta que falharia de qualquer jeito.

## Como reproduzir

Precisa de `bash`, `curl` e Docker, e do repositório do front clonado na pasta ao lado (ver "Rodar o sistema completo, em HTTPS" no [README](../README.md)).

```bash
docker compose -f docker-compose.yml up -d --build --wait    # modo entrega
scripts/verify-access.sh                                     # código de saída 0 só se tudo passar
```

O script lê do `.env` o administrador inicial, os usuários do banco e as portas (`HTTP_PORT`, `HTTPS_PORT`, `SCEA_PUBLIC_URL`). Ele não altera dados: faz um login, consultas e tentativas de conexão.

Na apresentação, três comandos mostram o essencial sem o script:

```bash
curl -I http://localhost/login                    # 301 para https://localhost/login          (RNF013)
curl -k https://localhost/api/institutions        # 401: sem token, o back-end não atende      (RNF011)
docker compose -f docker-compose.yml ps           # portas do sistema só no proxy; db sem porta (RNF012)
```

## Saída da última execução

```
SCEA access restrictions (QUA-02)  2026-10-11 21:22 -03  commit 01b7c52
Target: https://localhost

[0] Delivery mode (D22): only docker-compose.yml, without the development override
  PASS  proxy is running  [yes]
  PASS  backend is running  [yes]
  PASS  db is running  [yes]
  PASS  mailpit is running  [yes]
  PASS  db is only on the internal network  [scea_internal]
  PASS  backend is only on app, internal and mail  [scea_app scea_internal scea_mail]
  PASS  proxy is only on app and edge  [scea_app scea_edge]
  PASS  back-end runs with the prod profile  [yes]

[1] HTTPS between user, front-end and back-end (RNF013)
  PASS  http:// page redirects to https://  [301 https://localhost/login]
  PASS  http:// API call redirects, never reaches the back-end  [301 https://localhost/api/institutions]
  PASS  https:// serves the front-end  [200]
  PASS  TLS 1.3 accepted  [200]
  PASS  TLS 1.2 accepted  [200]
  PASS  proxy enables only TLS 1.2 and 1.3  [ssl_protocols TLSv1.2 TLSv1.3;]

[2] Back-end accepts only the front-end, with a valid token (RNF011)
  PASS  login of the administrator returns a token  [yes]
  PASS  without token  [401]
  PASS  with a forged token  [401]
  PASS  with a valid token  [200]
  PASS  preflight from another origin  [403]
  PASS  preflight from another origin gets no Access-Control-Allow-Origin  []
  PASS  valid token from another origin  [403]
  PASS  preflight from the front-end  [200]
  PASS  valid token from the front-end  [200]
  PASS  front-end is the origin allowed by CORS  [https://localhost]
  PASS  Swagger UI is off  [404]
  PASS  OpenAPI document is off  [404]

[3] Back-end out of reach, except through the proxy (RNF011, D23)
  PASS  backend publishes no port  []
  PASS  host port 8080 is closed  [no]
  PASS  proxy publishes only the HTTP and HTTPS ports  [0.0.0.0:443 0.0.0.0:80]
  PASS  mailbox is published only on this machine (D33)  [127.0.0.1:8025]
  PASS  proxy reaches backend:8080 (control)  [yes]
  PASS  container on the edge network reaches backend:8080  [no]

[4] Database reached only by the back-end, with a dedicated credential (RNF012)
  PASS  db publishes no port  []
  PASS  host port 5432 is closed  [no]
  PASS  back-end network reaches db:5432 (control)  [yes]
  PASS  proxy reaches db:5432  [no]
  PASS  container on the edge network reaches db:5432  [no]
  PASS  wrong password is accepted on the back-end network  [no]
  PASS  users connected over the network  [scea_app]
  PASS  superuser flag of scea_app  [f]
  PASS  create role and create database flags of scea_app  [f f]

[5] Back-end has no way out to the internet (D23, D25)
  PASS  proxy reaches 1.1.1.1:443 (control: this machine is online)  [yes]
  PASS  backend reaches 1.1.1.1:443  [no]

43 passed, 0 failed
```

### O script acusa o modo errado

Rodado no **modo desenvolvimento** (`docker compose up -d`, que mescla o override da D22), o mesmo script sai com código 1:

```
  FAIL  db is only on the internal network  [expected: scea_internal | got: scea_dev scea_internal]
  FAIL  mailbox is published only on this machine (D33)  [expected: 127.0.0.1:8025 | got: 127.0.0.1:1025 127.0.0.1:8025]
  FAIL  db publishes no port  [expected:  | got: 127.0.0.1:5432]
  FAIL  host port 5432 is closed  [expected: no | got: yes]
39 passed, 4 failed
```

É a proteção contra o risco registrado na D22: apresentar com o modo de desenvolvimento no ar, em que o banco tem porta local.

## Limites conhecidos

São pontos que a verificação encontrou e que o grupo aceitou, sem mudar o sistema.

1. **No Linux, a própria máquina alcança o IP dos containers.** O Docker cria no host uma interface para cada rede, mesmo as internas. Quem já está logado na máquina da demonstração consegue abrir `172.x.x.x:5432` (banco) e `172.x.x.x:8080` (back-end) pelo IP da rede, sem passar pelo proxy.
   - Outros containers **não** alcançam, e a máquina não escuta nas portas 8080 e 5432: é o que os blocos 3 e 4 medem. Outra máquina da rede só chegaria a essas portas, que estão fechadas. O teste a partir de um segundo computador não foi feito.
   - As outras barreiras continuam valendo nesse caminho: o banco exige a senha e o back-end responde 401 sem token (medido em 11/10/2026).
   - O RNF012 fala em "exposição a acessos externos", e este acesso não é externo. Fechar o caminho pediria regra de firewall na máquina, fora do escopo.
2. **Entre o proxy e o back-end o tráfego é HTTP** (custo aceito na D23). Ele corre dentro da rede `app`, que não tem saída nem porta publicada. O HTTPS do RNF013 vale para tudo o que sai do navegador.
3. **A caixa do Mailpit é HTTP, em `127.0.0.1:8025`** (D33). Ela faz o papel do servidor de e-mail externo e só abre na própria máquina.
4. **O certificado é autoassinado** (`CN=localhost`, válido por 1 ano), então o navegador mostra um aviso na primeira visita. Um par do `mkcert` em `docker/proxy/certs/` tira o aviso (D23).
5. **TLS 1.1 não é testado por conexão.** O `curl` e o OpenSSL atuais recusam o TLS 1.1 sozinhos, antes de falar com o servidor, e o teste passaria mesmo com o proxy mal configurado. Por isso o script lê os protocolos habilitados no Nginx em execução.
6. **O script não roda no pipeline.** A imagem do proxy precisa do clone do repositório do front, que é privado. A verificação é manual, antes da apresentação.

**Não foi feito:** conferir o cadeado em um navegador. As checagens são todas por `curl`, com o certificado autoassinado aceito (`-k`).
