Nephalem is a native PC port (source recompilation) of Diablo (1996) and its Hellfire expansion
for Windows and Android, built from the [DevilutionX](https://github.com/diasurgical/DevilutionX)
reconstructed source code. It is not an emulator, and game data is not included.

<p align="center">
  <img src="launcher/art/nephalem.png" width="160" alt="Nephalem" />
</p>

<h1 align="center">Nephalem</h1>

<p align="center">
  Diablo e Hellfire no Windows e no Android, com launcher próprio, painel de trapaças,
  upscale AMD FSR 1.0 e atualização automática.<br/>
  Baseado no <a href="https://github.com/diasurgical/DevilutionX">DevilutionX</a>.
</p>

<p align="center">
  <a href="https://github.com/Ald3b4r4n/Nephalem/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/Ald3b4r4n/Nephalem?color=b3261e"></a>
  <a href="https://github.com/Ald3b4r4n/Nephalem/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Ald3b4r4n/Nephalem/total?color=e0a030"></a>
</p>

**English:** Diablo and Hellfire for Windows and Android with a new launcher, an in-game cheat
panel, AMD FSR 1.0 upscaling and automatic updates. The app and the cheat panel are available in
English, Portuguese and Spanish. Game data is not included: you need `DIABDAT.MPQ` from your
original copy of Diablo.

**Español:** Diablo y Hellfire para Windows y Android con un launcher nuevo, panel de trucos dentro
del juego, escalado AMD FSR 1.0 y actualizaciones automáticas. La app y el panel de trucos están en
español, inglés y portugués. Los datos del juego no están incluidos: necesitas el `DIABDAT.MPQ` de
tu copia original de Diablo.

> **Os dados do jogo não estão incluídos.** É preciso o `DIABDAT.MPQ` da sua cópia original
> de Diablo (GOG ou CD). Para o Hellfire, também `hellfire.mpq`, `hfmonk.mpq`, `hfmusic.mpq`
> e `hfvoice.mpq`. O launcher importa os arquivos para você.

## Downloads

Na página de [releases](https://github.com/Ald3b4r4n/Nephalem/releases/latest):

| Arquivo | Plataforma |
| --- | --- |
| `Nephalem-x.y.z-windows-setup.exe` | Windows 10/11, instalador (atualiza sozinho) |
| `Nephalem-x.y.z-windows.msi` | Windows, pacote MSI |
| `Nephalem-x.y.z-windows-portable.zip` | Windows, sem instalação |
| `Nephalem-x.y.z-android.apk` | Android 8.0 ou superior (arm64, armv7, x86_64) |
| `SHA256SUMS.txt` | Somas de verificação |

## Recursos

### Launcher (Kotlin + Compose, desktop e Android)
- Interface responsiva: trilho lateral em telas largas, barra inferior no celular.
- Em português, inglês e espanhol (seletor na tela inicial). O idioma escolhido vale também para o
  jogo e para o painel de trapaças.
- Importação dos MPQs, escolha entre Diablo e Hellfire e botão **Jogar**.
- Tela **Gráficos**: filtro de upscale, resolução interna, nitidez, VSync, tela cheia,
  escala inteira, contador de FPS e opção para pular as aberturas.
- Tela **Sobre** com licenças e créditos.
- **Atualização automática** pelo GitHub Releases, com verificação SHA-256 (e da assinatura
  do APK no Android).

### Painel de trapaças (dentro do jogo, somente single player)
Abra com **Insert** ou **F10**, ou toque/clique no botão **NEPHALEM** no topo central.
**Tab** troca de aba e **Esc** fecha.
No Android, o botão **ITENS** ao lado do NEPHALEM liga/desliga os nomes dos itens no chão
(o mesmo que o **Alt** no PC); funciona também no multijogador.
- **Itens**: todos os itens base e únicos do jogo, com busca e categorias. Clique para criar o
  item normal; clique direito (ou toque longo) para criar uma versão mágica.
- **Jogador**: vida e mana infinitas, curar, +50.000 de ouro, subir de nível, atributos e magias
  no máximo, revelar o mapa, identificar tudo e pausar o jogo com o painel aberto.
- **Warp**: vai para qualquer andar (Tristram, Catedral, Catacumbas, Cavernas, Inferno e, no
  Hellfire, Colmeia e Cripta) e para os níveis de missão. Na cidade, leva direto para perto da
  fonte, do Wirt ou da Adria.
- **Missões**: mostra o estado de cada missão e permite conceder (ou refazer), concluir e
  resetar, inclusive as que o jogo não sorteou para a partida. Cada ação pede um segundo clique
  para confirmar. Quando preciso, o andar da missão é gerado de novo, e o que estava nele se perde.

### Gráficos
Filtros na GPU (OpenGL / OpenGL ES 2) aplicados no momento da apresentação:
- **AMD FSR 1.0** (EASU + RCAS): o jogo renderiza numa resolução menor e o FSR reconstrói a
  imagem até a resolução da tela, com os modos Ultra Qualidade, Qualidade, Equilibrado e
  Desempenho.
- **Nitidez (RCAS)**, **Pixels nítidos** (pixel art sem serrilhado) e **CRT retrô**.

**Texturas HD:** não existe um pacote HD pronto e livre para download que funcione com o
DevilutionX. Os projetos de arte HD existentes geram as texturas por IA a partir da cópia do
próprio jogador e usam forks com carregador próprio. Por isso o Nephalem melhora a imagem com
FSR e filtros.

## Compilar

Requisitos (Windows): [MSYS2](https://www.msys2.org/) UCRT64 com `gcc cmake ninja SDL2 SDL2_image
libsodium zlib bzip2 libpng gettext pkgconf`, JDK 17 e Android SDK com NDK 30 e CMake 3.31.
Não é preciso Android Studio nem emulador: o APK é gerado só pelo Gradle.

```powershell
# Uma vez: crie launcher\keystore.properties apontando para o seu keystore de release.
.\launcher\scripts\build.ps1            # motor + APK + instaladores em release\, e limpa os resíduos
.\launcher\scripts\release.ps1          # publica release\ como release no GitHub
```

Estrutura:
- `Source/nephalem/`: painel de trapaças e filtros de upscale (C++).
- `launcher/core`: configurações (`diablo.ini`), versões e cliente de releases.
- `launcher/ui`: interface Compose compartilhada.
- `launcher/desktop`: app Windows (Compose Desktop + jpackage).
- `launcher/android`: app Android (Compose + motor nativo via CMake).

## Licenças

O motor é o DevilutionX, distribuído sob a [Sustainable Use License](LICENSE.md): uso e
distribuição livres para fins não comerciais. Outros componentes estão em
[docs/nephalem/THIRD_PARTY.md](docs/nephalem/THIRD_PARTY.md). O README original do DevilutionX
está em [docs/README-devilutionx.md](docs/README-devilutionx.md).

Diablo e Hellfire são marcas da Blizzard Entertainment. Este projeto não é afiliado à Blizzard
e não distribui nenhum dado do jogo.
