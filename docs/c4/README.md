# Modelo C4 do SCEA

Diagramas de arquitetura do SCEA no modelo C4, escritos em PlantUML com a biblioteca C4-PlantUML que já vem no PlantUML (`!include <C4/...>`, funciona offline).

| Arquivo | Nível | Card |
|---|---|---|
| `c4-nivel1-contexto.puml` | 1 — Contexto | DOC-07 |
| `c4-nivel2-containers.puml` | 2 — Contêineres | DOC-07 |
| `c4-nivel3-frontend.puml` | 3 — Componentes do Front-End (arquitetura-alvo) | DOC-06 |
| `c4-nivel3-backend.puml` | 3 — Componentes do Back-End (arquitetura-alvo) | DOC-08 |
| `c4-comum.puml` | Configuração comum (legenda em português, tags, notas), incluída por todos os níveis | — |

Cada `.puml` tem ao lado o `.png` e o `.svg` gerados. Ao alterar a fonte, gere as imagens de novo e versione as três juntas.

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
