# Changelog

## 1.4.0
- Painel de trapaças, nova aba Missões: conceder, refazer, concluir ou resetar cada missão,
  inclusive as que não foram sorteadas na criação da partida.
- A categoria "Missão" da aba Itens agora se chama "Itens de missão".

## 1.3.0
- Painel de trapaças, aba Warp: destinos na cidade para perto da fonte, do Wirt e da Adria.
- O warp para Tristram agora chega ao lado da fonte, no centro da cidade.

## 1.2.1
- Android: o jogo agora vem com as traduções (português, espanhol e as demais); antes o APK
  saía sem elas e o jogo ficava sempre em inglês.
- O launcher passa o idioma escolhido ao jogo (--lang) no Android e no Windows.

## 1.2.0
- Android: botão ITENS no topo da tela do jogo, ao lado do NEPHALEM, que liga e desliga os
  nomes dos itens no chão (o mesmo que segurar Alt no PC). Funciona também no multijogador.

## 1.1.3
- Windows: corrige "Failed loading SDL3 library" ao iniciar o jogo; o pacote agora inclui
  o SDL3.dll que o SDL2.dll (sdl2-compat) carrega.

## 1.1.2
- Launcher Android: a arte aparece inteira na tela inicial, sob o título, e se funde ao
  fundo escuro em vez de ser cortada.
- Joystick virtual: o personagem começa a andar e muda de direção assim que o direcional
  é movido, sem esperar o próximo tique do jogo.

## 1.1.1
- Launcher: títulos e textos que apareciam quase pretos no fundo escuro agora usam a cor clara do tema.
- Notas de atualização sem marcação markdown e só no idioma escolhido.

## 1.1.0
- Launcher em português, inglês e espanhol, com seletor de idioma na tela inicial
  (padrão: idioma do sistema).
- O idioma escolhido também vale para o jogo (diablo.ini) e para o painel de trapaças.

## 1.0.1
- Android: corrige as cores com os filtros FSR/Nitidez/CRT (vermelho e azul trocados,
  imagem azulada).
- Botão NEPHALEM do painel de trapaças movido para o topo central da tela (no Android o
  canto direito fica sob o menu de toque) e maior em telas de toque.

## 1.0.0
- Launcher novo para Windows e Android (Kotlin + Compose), com tela Sobre e atualização
  automática pelo GitHub Releases.
- Painel de trapaças no jogo: todos os itens, vida e mana infinitas, warp para qualquer andar.
- Upscale AMD FSR 1.0 e filtros de nitidez, pixels nítidos e CRT na GPU.
- APK Android gerado só com Gradle (sem Android Studio nem emulador).
