# Modelo C4 do SCEA

Diagramas de arquitetura do SCEA no modelo C4, escritos em PlantUML com a biblioteca C4-PlantUML que já vem no PlantUML (`!include <C4/...>`, funciona offline).

| Arquivo | Nível | Card |
|---|---|---|
| `c4-nivel1-contexto.puml` | 1 — Contexto | DOC-07 |
| `c4-nivel2-containers.puml` | 2 — Contêineres | DOC-07 |
| `c4-nivel3-frontend.puml` | 3 — Componentes do Front-End | DOC-06 |
| `c4-nivel3-backend.puml` | 3 — Componentes do Back-End | DOC-08 |
| `c4-comum.puml` | Configuração comum (legenda em português, tags, notas), incluída por todos os níveis | — |

Cada `.puml` tem ao lado o `.png` e o `.svg` gerados. Ao alterar a fonte, gere as imagens de novo e versione as três juntas.

O nível 3 mostra os componentes como estão no código; a [matriz de rastreabilidade](../DOC-09-MATRIZ-RASTREABILIDADE.md) confere cada componente contra o pacote ou a pasta dele.

## PDF para entrega (artefato 3)

[`C4_SCEA.pdf`](C4_SCEA.pdf) reúne os níveis 1 a 3: capa e uma página por diagrama, com os diagramas em vetor (dá para ampliar sem perder nitidez). O nível 1 sai em A4 paisagem, o nível 2 em A4 retrato e os dois do nível 3 em A3 paisagem. O formulário aceita até 10 MB; o arquivo tem cerca de 1 MB.

O PDF sai dos `.svg` desta pasta pelo script `scripts/c4_pdf.py`, que fica fora dos repositórios (com o Scrum Master) e usa o Chrome headless, as fontes de `docs/identidade-visual/fonts` e a DejaVu Sans dos diagramas. Ao alterar um diagrama, gere o `.svg` e depois o PDF de novo.

## Como gerar as imagens

Precisa de Java 17+ e do `plantuml.jar` ([download](https://github.com/plantuml/plantuml/releases/latest)). Não precisa do Graphviz: o `c4-comum.puml` usa o layout embutido (`smetana`).

```bash
cd docs/c4
java -jar plantuml.jar -charset UTF-8 -tpng *.puml
java -jar plantuml.jar -charset UTF-8 -tsvg *.puml
```

O aviso `no image in c4-comum.puml` é esperado: o arquivo comum só é incluído e não gera imagem.

Também funciona pela extensão PlantUML do VS Code ou do IntelliJ.

## Fontes

Documento de Requisitos v1.2 (RNF007 a RNF014, RNF018 a RNF022, RNF029) e `docs/DECISOES.md` (D04, D09, D15, D16, D22, D23, D25).
