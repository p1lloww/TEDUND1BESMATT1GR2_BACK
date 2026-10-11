# Padrão de API do Back-End (GES-06)

Regras comuns a todos os endpoints REST/JSON do SCEA. Requisitos: RNF003, RNF015, RNF021, RNF022, RNF028.
O código do padrão fica em `br.edu.ucsal.as.scea.shared` (`shared.exception`, `shared.web.error`, `shared.web.sanitization` e `shared.web.OpenApiConfig`).

## 1. DTOs: nenhuma entidade exposta

- Controllers recebem e devolvem **só DTOs** (`record`), nunca entidades JPA.
- Nomes em inglês (D20): `XxxRequest` para entrada e `XxxResponse` para saída. Ex.: `CreateInstitutionRequest`, `InstitutionResponse`. Os nomes dos campos do JSON seguem os do record.
- A conversão entidade ↔ DTO fica no serviço (ou num mapper do módulo), não no controller.
- Toda entrada leva Bean Validation, e o controller usa `@Valid`:

```java
public record CreateInstitutionRequest(
        @NotBlank @Size(max = 20) String acronym,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = "\\d{10,11}", message = "Informe DDD + número, só dígitos.") String phone) {
}

@PostMapping
@ResponseStatus(HttpStatus.CREATED)
public InstitutionResponse create(@Valid @RequestBody CreateInstitutionRequest request) { ... }
```

- Bean Validation cobre **formato** (obrigatório, tamanho, e-mail). **Regras de negócio** (IES ativa, reitor único etc.) ficam no serviço e lançam as exceções da seção 3 (RNF022).

## 2. Formato único de erro

Toda resposta de erro tem este corpo (`ApiError`):

```json
{
  "status": 400,
  "error": "Requisição inválida",
  "message": "Há campos inválidos na requisição.",
  "path": "/institutions",
  "timestamp": "2026-10-05T17:30:00-03:00",
  "fields": [
    { "field": "acronym", "message": "Campo obrigatório." },
    { "field": "email", "message": "E-mail inválido." }
  ]
}
```

- `fields` só aparece quando o erro é de campo; os textos de `error` e `message` são sempre em português. O front mostra cada mensagem junto ao campo (RNF003).
- As mensagens padrão da Bean Validation estão em pt-BR em `src/main/resources/ValidationMessages.properties`.
  Para uma mensagem específica, use `message = "..."` na anotação.
- Stack trace, SQL e nomes de classes **nunca** vão para o cliente. Erros 500 são logados no servidor.

| Situação | Status |
|---|---|
| Campo inválido, JSON malformado, campo desconhecido no JSON, parâmetro ausente ou de tipo errado | 400 |
| `ResourceNotFoundException` ou endereço inexistente | 404 |
| Método HTTP errado | 405 |
| `ConflictException` ou violação de restrição do banco (unique, FK) | 409 |
| Content-Type diferente de JSON | 415 |
| `BusinessRuleException` | 422 |
| Qualquer outro erro | 500 |

## 3. Exceções de negócio

Lance nos serviços (nunca trate no controller). A mensagem vai direto para o usuário, então deve estar em pt-BR.

```java
throw new ResourceNotFoundException("IES não encontrada.");                          // 404
throw new ConflictException("acronym", "Já existe uma IES com esta sigla.");          // 409
throw new BusinessRuleException("institutionId", "A IES informada está inativa.");    // 422 (RN008)
```

O primeiro argumento (opcional) é o campo do DTO, para o front destacar o campo certo.

## 4. Sanitização de entradas

Feita automaticamente em todo `String` que chega pela API (corpo JSON, `@RequestParam`, `@PathVariable`):
remove espaços nas pontas e caracteres de controle invisíveis, e transforma texto vazio em `null`.

- Campos que precisam chegar exatamente como digitados (ex.: **senha**) levam `@NoSanitization`:

```java
public record ChangePasswordRequest(@NoSanitization @NotBlank @Size(min = 8) String newPassword) {}
```

- A sanitização é uma camada a mais. Ela não dispensa a validação dos DTOs nem as consultas parametrizadas.
- Tags HTML **não** são removidas: isso apagaria texto legítimo (`Lab 2 <Bloco B>`, `capacidade < 30`) sem impedir XSS de verdade.
  O XSS é evitado na **saída**: o Angular escapa os valores interpolados (`{{ }}`). No front, não usar `innerHTML` nem `bypassSecurityTrust*` com dados vindos da API.

## 5. Consultas parametrizadas (sem SQL concatenado)

Proibido montar SQL/JPQL juntando texto vindo do usuário. Use sempre parâmetros:

```java
// Certo: consulta derivada do Spring Data
Optional<Institution> findByAcronymIgnoreCase(String acronym);

// Certo: @Query com parâmetro nomeado
@Query("select i from Institution i where i.status = :status and lower(i.name) like lower(concat('%', :name, '%'))")
List<Institution> search(@Param("status") Status status, @Param("name") String name);

// ERRADO: concatenação (SQL Injection)
em.createQuery("select i from Institution i where i.name = '" + name + "'");
```

O mesmo vale para `JdbcTemplate` (use `?` ou `NamedParameterJdbcTemplate`).

## 6. Swagger / OpenAPI (RNF028)

Disponível em desenvolvimento:

- Interface: <http://localhost:8080/swagger-ui.html>
- JSON: <http://localhost:8080/v3/api-docs>

No perfil de entrega (`SPRING_PROFILES_ACTIVE=prod`) os dois ficam desligados.
Documente os endpoints com `@Tag` no controller e `@Operation(summary = "...")` nos métodos.

## 7. Outras convenções

- Recursos no plural, em inglês e minúsculas (`/institutions`, `/academic-centers`).
- Datas e horas no JSON em ISO-8601 (`2026-03-13`, `07:00`). A formatação dd/mm/aaaa é feita no front (RNF005).
- Campos desconhecidos no JSON são recusados (400), o que evita que o cliente tente preencher campos que não deveria (ex.: `status`, `id`).
- Inativação é um endpoint próprio (ex.: `PATCH /institutions/{id}/deactivate`). Não existe `DELETE` (D07).

## 8. Listagens paginadas e filtros (RF020, EST-05)

As listagens do administrador (`GET /institutions`, `/academic-centers`, `/courses`, `/professors`) seguem o mesmo padrão. As demais listagens podem adotá-lo quando crescerem.

- **Paginação:** parâmetros `page` (começa em 0, padrão 0) e `size` (padrão 20, máximo 100). Valores fora disso respondem 400. A ordem é fixa no servidor (sigla ou nome, com o `id` como desempate), então o cliente não escolhe a ordenação.
- **Resposta:** objeto `PageResponse` com `content`, `page`, `size`, `totalElements` e `totalPages`. Não se usa o `Page` do Spring, cujo JSON não é um contrato estável.
- **Filtros opcionais, que se somam (E):**

| Rota | Filtros |
|---|---|
| `/institutions` | `name`, `acronym`, `status` |
| `/academic-centers` | `name`, `institutionId`, `status` |
| `/courses` | `acronym`, `description` (o nome do curso), `centerId`, `status` |
| `/professors` | `name`, `registrationNumber`, `centerId`, `status` |

- **Texto:** os filtros de texto casam por "contém", sem diferenciar maiúsculas de minúsculas. Os caracteres `%`, `_` e `\` digitados são buscados como texto comum, não como curinga. Acentos continuam diferenciando.
- **Implementação:** `Specification` (Criteria API) com os valores sempre como parâmetros (seção 5); o texto é montado por `shared.persistence.TextSearch` e a página por `shared.persistence.Paging`.
