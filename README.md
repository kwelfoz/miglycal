# Miglycal

Miglycal é um leitor de música Android focado numa biblioteca local, reprodução em segundo plano e uma interface escura de estilo terminal.

## Funcionalidades
- Biblioteca local por pastas, pesquisa e playlists editáveis.
- Fila de reprodução: adicionar no fim ou tocar a seguir, saltar para uma faixa, remover e reordenar.
- Estatísticas locais: tempo ouvido e faixas, artistas, álbuns, pastas e playlists mais ouvidos.
- Equalizador interno de 10 bandas, com presets (Bass Boost, Treble, Rock, Pop, Bass Reducer, Bass + Voz e Realçar Voz), processamento PCM no Media3 e compensação automática de ganho para reduzir clipping.
- Leitura de formatos de áudio indexados pelo Android, incluindo MP3, FLAC, M4A/M4B, AAC, WAV, Ogg/Vorbis, Opus, AMR e outros formatos de áudio indexados pelo MediaStore. A reprodução efetiva depende dos descodificadores disponíveis no dispositivo.
- Capas locais, procura de capas, letras e edição de etiquetas.
- Metadados de álbuns via MusicBrainz e capas via Cover Art Archive. Não são usadas biografias ou descrições online.

## Requisitos
- Android 8.0 (API 26) ou superior.
- Acesso à biblioteca de áudio e às pastas escolhidas no primeiro arranque.

## Compilação
Abre o projeto no Android Studio ou executa:

```bash
./gradlew assembleDebug
```

O APK de lançamento é assinado apenas com os segredos configurados no GitHub Actions. O keystore e as passwords não devem ser guardados no repositório.
