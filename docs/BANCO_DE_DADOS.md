# Banco de Dados e Migrations — SCEA

Convenções do esquema PostgreSQL e das migrations (Flyway). Complementa o [Guia do Sistema](GUIA_DO_SISTEMA.md); em caso de conflito, valem o Documento de Requisitos e as Decisões.

Referências: RNF026 (integridade referencial), RNF022 (regras no back-end), D07 (sem exclusão), D16 (fronteiras dos módulos), D20 (código em inglês), D21 (ids em UUID), D22 (acesso ao banco em desenvolvimento).

---

## 1. Princípios

1. **O banco garante a integridade, o back-end garante a regra.** Toda regra de negócio e validação é implementada no `service` (RNF022). As restrições do banco (`NOT NULL`, `UNIQUE`, `CHECK`, FK) são a segunda linha de defesa: impedem que um erro de código grave dado inválido (RNF026).
2. **Cada módulo é dono das suas tabelas** (D16). Só o próprio módulo lê e grava nelas; os outros usam a `api` do módulo.
3. **Dentro do módulo, FK. Entre módulos, só o id.** Nenhuma tabela referencia tabela de outro módulo com `REFERENCES`. A coluna é só um `uuid`, e a existência do registro é verificada pelo `service`, pela API pública do outro módulo.
4. **Nada é excluído** (D07). Cadastros são inativados, e não há `DELETE` nas telas. As FKs usam o comportamento padrão (`NO ACTION`/`RESTRICT`), nunca `ON DELETE CASCADE`.
5. **Migration aplicada nunca é editada.** Para corrigir, cria-se uma nova migration.

## 2. Estrutura das migrations

Um único Flyway, com uma pasta por módulo:

```
src/main/resources/db/migration/
├── academic/
├── identity/
├── spaces/
├── requests/
└── audit/
```

As pastas são listadas em `spring.flyway.locations` no `application.yaml`. Todas as tabelas, inclusive `flyway_schema_history`, ficam no schema `scea`, criado no script de init do Docker. Nas migrations, **não** se escreve o prefixo do schema: o `search_path` resolve.

### Nome do arquivo

```
V<yyyyMMddHHmm>__<módulo>_<descrição_em_snake_case>.sql
```

Exemplos:

```
academic/V202610061030__academic_create_institution.sql
identity/V202610061045__identity_create_user_account.sql
```

- A **versão é a data e hora** em que a migration foi criada. O número do Flyway é global entre as pastas, e numeração sequencial (`V2`, `V3`) colide quando várias pessoas criam migrations em paralelo.
- O módulo aparece no nome do arquivo e a descrição fica em inglês (D20).
- Uma migration cria ou altera tabelas de **um único módulo**.
- Se o Flyway reclamar de versão fora de ordem depois de um `git pull` (migration de outro dev com data anterior à sua já aplicada), recrie o banco local com `docker compose down -v`.

## 3. Nomes

| Item | Regra | Exemplo |
|---|---|---|
| Tabela | `<módulo>_<entidade>`, singular, inglês, `snake_case` | `academic_professor` |
| Coluna | `snake_case`, inglês | `registration_number` |
| Chave primária | `pk_<tabela>` | `pk_academic_professor` |
| Chave estrangeira | `fk_<tabela>_<referência>` | `fk_academic_course_center` |
| Único | `uq_<tabela>_<coluna>` | `uq_identity_user_account_login` |
| Check | `ck_<tabela>_<regra>` | `ck_requests_reservation_time_range` |
| Índice | `ix_<tabela>_<coluna>` | `ix_requests_reservation_space_id` |

O prefixo do módulo evita colisão de nomes no schema único e deixa claro de quem é a tabela. Os termos em inglês seguem o glossário do Guia do Sistema.

## 4. Identificadores (D21)

Todo id é `uuid`, **gerado pela aplicação**. No banco não há `DEFAULT`; no JPA:

```java
@Id
@GeneratedValue(strategy = GenerationType.UUID)
private UUID id;
```

```sql
id uuid NOT NULL,
CONSTRAINT pk_identity_user_account PRIMARY KEY (id)
```

## 5. Chaves estrangeiras

**Dentro do módulo:** FK normal, com `NOT NULL` quando o vínculo for obrigatório.

```sql
institution_id uuid NOT NULL,
CONSTRAINT fk_academic_center_institution
    FOREIGN KEY (institution_id) REFERENCES academic_institution (id)
```

**Entre módulos:** só a coluna, sem `REFERENCES`. Documente o destino num comentário SQL.

```sql
-- Id do centro acadêmico, do módulo academic. Sem FK (D16);
-- a existência é validada pelo service via API pública.
academic_center_id uuid NOT NULL,
```

Referências cruzadas previstas (todas só com id):

| Coluna | Vem de | Aponta para |
|---|---|---|
| `identity_user_account.professor_id` (opcional: o admin inicial não tem docente) | `identity` | `academic_professor` |
| `spaces_space.academic_center_id` | `spaces` | `academic_center` |
| `requests_reservation.space_id` | `requests` | `spaces_space` |
| `requests_reservation.requester_professor_id`, `requester_center_id`, `reviewed_by_professor_id` | `requests` | `academic_professor`, `academic_center` |
| `requests_software_request.computer_lab_id` | `requests` | `spaces_space` (laboratório) |
| `academic_professor_status_history.changed_by_account_id` | `academic` | `identity_user_account` |
| `audit_log.actor_account_id`, `entity_id` | `audit` | qualquer módulo |

**Ciclo dentro do módulo (D19):** o coordenador do CA é opcional e é um docente, e o docente tem um CA obrigatório. Para evitar a dependência circular, o coordenador não é uma coluna do CA: fica numa tabela de histórico (`academic_center_coordinator`), preenchida quando o docente já existe.

## 6. Restrições

- **`NOT NULL`** em tudo que a regra de negócio exige (por exemplo, RN003, RN005, RN006, RN013).
- **`UNIQUE`** para o que é único: login da conta sem diferenciar maiúsculas de minúsculas (RN027), por índice em `lower(login)`; matrícula do docente.
- **Vigência única** (RN001, RN002, RN004: um reitor, pró-reitor ou coordenador vigente por vez): o histórico fica numa tabela com `started_at` e `ended_at`, e o vigente é o que não tem `ended_at`. Um índice único parcial garante que só exista um.

  ```sql
  CREATE UNIQUE INDEX uq_academic_rector_current
      ON academic_rector (institution_id) WHERE ended_at IS NULL;
  ```

- **`CHECK` para valores fixos**, com `varchar`, em vez de `ENUM` do PostgreSQL (mais fácil de evoluir). Os valores são os do glossário:

  ```sql
  status varchar(10) NOT NULL,
  CONSTRAINT ck_academic_course_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
  ```

- **`CHECK` de consistência entre colunas da mesma linha**, como `end_time > start_time` (RN017) e justificativa obrigatória quando a solicitação é reprovada (RN021).
- **`CHECK` só compara colunas da própria linha.** A RN017 ("data de uso não anterior à data da solicitação") entra como `CHECK (usage_date >= request_date)`, porque as duas datas são colunas da reserva. O que depende do **relógio** (por exemplo, "a data da solicitação é hoje") não vai em `CHECK`: fica só no `service`.
- **Sobreposição de reservas (RN019, RNF025):** pode ser reforçada por uma *exclusion constraint* (`EXCLUDE USING gist`, extensão `btree_gist`), só para reservas aprovadas. Exige criar a extensão no script de init, pois o usuário da aplicação não tem `CREATE` no banco. Depende de decisão do grupo antes de ser adotada.

## 7. Tabelas criadas (GES-05)

Uma migration por módulo, em `db/migration/<módulo>/`:

| Módulo | Tabelas |
|---|---|
| `academic` | `institution`, `rector`, `pro_rectorate`, `pro_rectorate_appointment`, `center`, `center_coordinator`, `professor`, `professor_status_history`, `shift`, `course`, `course_shift`, `course_coordinator` |
| `identity` | `user_account`, `user_account_role` |
| `spaces` | `space`, `computer_type`, `computer_lab`, `installed_software`, `installed_software_subject` |
| `requests` | `reservation`, `software_request`, `software_request_item` |
| `audit` | `log` (somente inclusão, D08, AUD-02: o usuário do back não tem `UPDATE`, `DELETE` nem `TRUNCATE` na tabela, e gatilhos recusam os três para qualquer usuário) |

Todas as tabelas levam o prefixo do módulo (`academic_center`, `identity_user_account`...).

Ficaram **fora** de propósito, para os cards de cada módulo: a tabela de sessão/token do login (D09), os dados iniciais (administrador, turnos, tipos de computador) e a restrição de sobreposição de reservas (RN019, seção 6).

## 8. Rodar do zero

Pelo compose, com a aplicação rodando na IDE ou pelo Maven (D22):

```powershell
docker compose down -v      # apaga o volume; o script de init roda de novo
docker compose up -d
docker compose ps           # esperar o db ficar "healthy"
.\mvnw spring-boot:run
```

No log, o Flyway deve mostrar `Successfully validated N migrations` e `Successfully applied N migrations`. Confira as tabelas:

```powershell
docker compose exec db psql -U scea_admin -d scea -c "\dt scea.*"
```

A porta publicada no computador é `127.0.0.1:${DB_PORT:-5432}`. Se a 5432 estiver ocupada por outro PostgreSQL, defina `DB_PORT=5433` no seu `.env`; o `application.yaml` usa a mesma variável. O `.env` não é versionado.

O host do banco vem de `DB_HOST`, com padrão `localhost` (back-end rodando na IDE). Quando o back-end rodar em container (GES-09, D23), o compose define `DB_HOST=db`, o nome do serviço do banco na rede interna.

## 9. Checklist de um PR com migration

- [ ] O arquivo está na pasta do módulo e o nome segue `V<data>__<módulo>_<descrição>.sql`.
- [ ] Todas as tabelas têm o prefixo do módulo.
- [ ] Nenhuma FK aponta para tabela de outro módulo.
- [ ] Os ids são `uuid`, sem `DEFAULT`, e a entidade usa `GenerationType.UUID`.
- [ ] Vínculos obrigatórios têm `NOT NULL`; valores fixos têm `CHECK`.
- [ ] Nenhuma migration já aplicada foi alterada.
- [ ] `docker compose down -v` seguido de subir a aplicação roda sem erro.
- [ ] A validação da regra de negócio está no `service` (RNF022), não só no banco.
