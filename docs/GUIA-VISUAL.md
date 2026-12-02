# Abridor ZIP — Guia visual

## Direção
Interface Android nativa, escura, tecnológica e legível. Paleta azul-marinho com azul elétrico, ciano e verde-limão para ações positivas.

## Cores
- Fundo principal: `#061326`
- Fundo secundário: `#081B32`
- Cartão: `#102947`
- Cartão elevado: `#15365B`
- Azul primário: `#078BFF`
- Ciano: `#16D7F2`
- Verde de sucesso: `#8BEA36`
- Texto: `#F4F8FF`
- Texto secundário: `#A8BED8`
- Erro/destrutivo: `#FF4D57`

## Componentes
- Botão primário: gradiente azul, texto branco em negrito, cantos de 14dp.
- Botão secundário: cartão azul-marinho com contorno azul discreto.
- Cartões: fundos em camadas, contorno azul sutil, cantos entre 15 e 22dp.
- Busca: campo escuro com contorno e dica em azul acinzentado.
- Alertas: tema escuro, texto claro e destaque ciano.
- Lista: linhas em cartões independentes, ícone/miniatura à esquerda, nome e metadados à direita.
- Visualizador: cabeçalho escuro, área de mídia quase preta, navegação inferior com anterior/próximo.

## Telas incluídas
1. Início / painel de arquivos extraídos.
2. Seleção de ZIP pelo seletor nativo Android.
3. Extração em andamento e estado de progresso.
4. Lista de arquivos e pastas.
5. Busca global e ordenação por nome/data.
6. Visualizador de imagens, HTML, áudio/vídeo, PDF e texto.
7. Ação Abrir com aplicativo externo.
8. Estados vazios, erro e sucesso.

## Pop-ups e feedbacks
- Confirmar exclusão de item.
- Confirmar exclusão de todo o conteúdo extraído.
- Erro de extração.
- Toast de extração concluída.
- Toast de tipo sem aplicativo compatível / falha ao abrir externamente.
- Aviso de extração já em andamento.

## Notas técnicas
O projeto original foi mantido como base: extração permanece em armazenamento privado `filesDir/conteudo`, a seleção usa o Storage Access Framework e a extração mantém proteção contra Zip Slip por caminho canônico. O visual foi atualizado sem substituir a lógica de extração e visualização existente.
