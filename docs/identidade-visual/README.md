# Identidade visual do SCEA

O livro da marca: símbolo, cores, tipografia, forma, componentes e voz.

- **Para ler:** [`SCEA_Identidade_Visual.pdf`](SCEA_Identidade_Visual.pdf), 16 páginas em A4 paisagem.
- **Para editar:** `SCEA_Identidade_Visual.html` (conteúdo) e `livro.css` (aparência). As capturas de tela ficam em `img/` e as fontes em `fonts/`.

## Como atualizar o PDF

Depois de editar o HTML ou o CSS, gere o PDF de novo a partir desta pasta:

```bash
google-chrome --headless --no-pdf-header-footer \
  --print-to-pdf=SCEA_Identidade_Visual.pdf \
  "file://$PWD/SCEA_Identidade_Visual.html"
```

Qualquer navegador baseado no Chromium serve. Abrir o HTML e usar "Imprimir → Salvar como PDF", sem margens e com gráficos de plano de fundo, dá o mesmo resultado.

## O que precisa andar junto

- Os valores de cor, espaço e raio do livro são os de `src/styles/_tokens.scss`, no repositório do front. Mudou um token lá, atualize o livro aqui.
- As capturas de `img/` vêm do front: do guia de estilo (`/guia-de-estilo`, só em desenvolvimento) e das telas de login. Se um componente mudar de aparência, refaça a captura correspondente.
- As fontes do livro ficam em `fonts/` e são cópias das que o front serve em `public/fonts`.
