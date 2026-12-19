# VYBE Player para Android

Versão Android do VYBE Player: **toca músicas, organiza playlists e baixa do YouTube direto no celular**.

- Interface: Kotlin + Jetpack Compose (abas Player, Baixar e Config)
- Áudio: Media3 / ExoPlayer, com notificação e tocando em segundo plano
- Downloads: yt-dlp + ffmpeg embutidos (biblioteca youtubedl-android), em serviço de primeiro plano
- As subpastas de `Music/VYBE` viram playlists, como no programa do computador

## Como gerar o APK (sem instalar nada no computador)

1. Crie uma conta e um repositório novo no GitHub (pode ser privado).
2. Envie **todos** os arquivos desta pasta, incluindo a pasta oculta `.github`.
   Se o envio por arrastar não levar a `.github`, use *Add file > Create new file*, digite
   `.github/workflows/build.yml` e cole o conteúdo do arquivo que está nesse caminho.
3. Abra a aba **Actions** do repositório. O build roda sozinho a cada envio (ou clique em *Run workflow*).
4. Quando terminar (uns 5 a 10 minutos), abra a execução e baixe o arquivo **VYBE-Player-APK** em *Artifacts*.
   Descompacte o zip: dentro está o `.apk`.
5. Passe o `.apk` para o celular e instale. O Android vai pedir para permitir instalar de "fontes desconhecidas".

Se o build falhar, abra a execução em Actions, copie o erro vermelho e me envie.

## Usando

- **Baixar:** cole um link do YouTube ou digite o nome da música. Marque "Baixar a playlist inteira" para playlists.
- **Player:** toque numa música; use as playlists (chips no topo), aleatório e repetir.
- **Config:** importar `cookies.txt` e atualizar o yt-dlp.
- Os arquivos ficam em `Android/data/com.vybe.player/files/Music/VYBE` (o caminho aparece na aba Config).

## Se o YouTube bloquear

O erro "Sign in to confirm you're not a bot" também pode aparecer no celular. Exporte um `cookies.txt` do YouTube
no navegador do computador e importe em Config > Importar cookies.txt. Se os downloads pararem de funcionar de uma
hora para outra, use Config > Atualizar yt-dlp.

## Limitações desta primeira versão

- Não foi compilado nem testado no aparelho antes da entrega: podem aparecer erros de build ou ajustes de interface.
- Sem prévia da playlist, sem clipes de vídeo, sem papel de parede e sem Spotify (só YouTube).
- Só toca músicas baixadas pelo próprio app.
- O APK gerado é de depuração (assinado com a chave de debug), próprio para uso pessoal e para o curso.
- A biblioteca youtubedl-android é GPL-3.0, então este app também deve seguir a GPL-3.0 se for distribuído.
- Lojas como a Google Play proíbem apps que baixam do YouTube: instale o APK direto no celular.
