package app.miglycal.ui

/**
 * Central translations for visible interface text. Artist biographies, song metadata,
 * playlist names and file/folder names are content and should not be translated.
 */
fun localizeText(raw: String, language: String): String {
    val english = language == "en"
    val bracketed = raw.startsWith("[") && raw.endsWith("]") && raw.length >= 2
    val marker = when {
        raw.startsWith("# ") -> "# "
        raw.startsWith("> ") -> "> "
        raw.startsWith("! ") -> "! "
        else -> ""
    }
    val marked = marker.isNotEmpty()
    val value = when {
        bracketed -> raw.substring(1, raw.length - 1)
        marked -> raw.removePrefix(marker)
        else -> raw
    }

    val pairs = listOf(
        "pesquisa" to "search",
        "✓ álbum" to "✓ album",
        "✓ artista álb." to "✓ album artist",
        "✓ ano" to "✓ year",
        "✓ género" to "✓ genre",
        "✓ comentário" to "✓ comment",
        "álbum" to "album",
        "álbuns" to "albums",
        "editar etiquetas do álbum" to "edit album tags",
        "etiquetas do álbum" to "album tags",
        "campos a aplicar" to "fields to apply",
        "valores diferentes" to "different values",
        "aplicação" to "apply",
        "guardar em todas" to "save to all",
        "tracklist" to "tracklist",
        "não há faixas locais associadas a este álbum." to "no local tracks are linked to this album.",
        "seleciona pelo menos um campo para aplicar." to "select at least one field to apply.",
        "título e artista de cada faixa ficam intactos." to "each track's title and artist remain unchanged.",
        "as alterações selecionadas são aplicadas apenas aos campos assinalados." to "only selected fields are applied.",
        "biblioteca" to "library",
        "pastas" to "folders",
        "tudo" to "all",
        "rescan" to "scan again",
        "bloquear" to "block",
        "adicionar à playlist" to "add to playlist",
        "editar etiquetas" to "edit tags",
        "bloquear pasta" to "block folder",
        "voltar" to "back",
        "tocar" to "play",
        "aleat." to "shuffle",
        "selecionar" to "select",
        "todas" to "select all",
        "limpar" to "clear selection",
        "fila" to "queue",
        "+playlist" to "+playlist",
        "cancelar" to "cancel",
        "+ nova" to "+ new",
        "nova playlist" to "new playlist",
        "criar" to "create",
        "renomear" to "rename",
        "apagar" to "delete",
        "remover da playlist" to "remove from playlist",
        "guardar" to "save",
        "apagar playlist" to "delete playlist",
        "nova" to "new",
        "criar e adicionar" to "create and add",
        "definições" to "settings",
        "paleta" to "accent colour",
        "pastas bloqueadas" to "blocked folders",
        "nenhuma. bloqueia pastas na biblioteca." to "none. block folders from the library.",
        "desbloquear" to "unblock",
        "sobre" to "about",
        "vazia. abre uma pasta na biblioteca e usa selecionar > +playlist." to "empty. Open a folder in the library and use select > +playlist.",
        "a carregar letra..." to "loading lyrics...",
        "dar acesso" to "grant access",
        "o miglycal precisa de acesso ao áudio do telemóvel para listar a tua música (flac e mp3)." to "Miglycal needs audio access to list the music on your phone (FLAC and MP3).",
        "a procurar música..." to "scanning for music...",
        "nenhuma faixa flac/mp3 encontrada." to "no FLAC/MP3 tracks found.",
        "desconhecido" to "unknown",
        "etiquetas" to "tags",
        "título" to "title",
        "artista" to "artist",
        "álbum" to "album",
        "artista álb." to "album artist",
        "ano" to "year",
        "faixa nº" to "track no.",
        "disco nº" to "disc no.",
        "género" to "genre",
        "comentário" to "comment",
        "tags online" to "online tags",
        "Pesquisa etiquetas completas através do MusicBrainz. As versões digitais são preferidas; os restantes lançamentos só aparecem se não houver correspondências digitais." to "Search MusicBrainz for full tags. Digital releases are preferred; other releases appear only when no digital matches are found.",
        "procurar tags completas" to "find full tags",
        "usar" to "use",
        "capa" to "artwork",
        "atual" to "current",
        "escolher ficheiro local" to "choose local file",
        "procurar capa online" to "search artwork online",
        "pesquisa manual" to "manual search",
        "pesquisar capa" to "search artwork",
        "letra" to "lyrics",
        "procurar letra online" to "search lyrics online",
        "música" to "music",
        "pesquisar letras" to "search lyrics",
        "tocar para selecionar" to "tap to select",
        "sincronizada" to "synced",
        "normal" to "plain",
        "ao guardar: grava a letra sincronizada (formato LRC) no campo de letra do ficheiro." to "when saving: writes synced lyrics (LRC format) to the file's lyrics field.",
        "ao guardar: grava a letra normal no campo de letra do ficheiro." to "when saving: writes plain lyrics to the file's lyrics field.",
        "log" to "log",
        "pausa" to "pause",
        "a tocar" to "now playing",
        "shuf" to "shuffle",
        "sem capa" to "no cover",
        "na tua biblioteca" to "in your library",
        "fotografia indisponível" to "photo unavailable",
        "a carregar fotografia..." to "loading photo...",
        "álbum desconhecido" to "unknown album",
        "não foram encontradas músicas deste artista nas pastas selecionadas." to "no music by this artist was found in your selected folders.",
        "Começar agora" to "Get started",
        "Um leitor de música para a tua coleção local." to "A music player for your local collection.",
        "Configuração inicial" to "Initial setup",
        "Escolhe a língua, a cor e as pastas onde guardas a tua música." to "Choose the language, accent colour and folders where your music is stored.",
        "Idioma" to "Language",
        "Cor de destaque" to "Accent colour",
        "Pastas de música" to "Music folders",
        "Apenas as músicas destas pastas aparecem na biblioteca. Podes alterar isto mais tarde nas definições." to "Only music in these folders appears in your library. You can change this later in Settings.",
        "Começar a usar o Miglycal" to "Start using Miglycal",
        "Escolhe pelo menos uma pasta de música para continuar." to "Choose at least one music folder to continue.",
        "Configura a tua biblioteca de música" to "Set up your music library",
        "Escolhe as pastas onde guardas música e uma cor de destaque. Podes alterar isto mais tarde nas definições." to "Choose the folders where your music is stored and pick an accent colour. You can change these later in Settings.",
        "cor de destaque" to "accent colour",
        "começar a usar o Miglycal" to "start using miglycal",
        "escolhe pelo menos uma pasta de música para continuar." to "choose at least one music folder to continue.",
        "Esta localização não é suportada. Escolhe uma pasta no armazenamento interno partilhado ou num cartão SD." to "This folder location is not supported. Choose a folder in shared internal storage or an SD card.",
        "pastas de música" to "music folders",
        "Só aparecem na biblioteca os ficheiros de áudio destas pastas. O Android abre o seletor de pastas do sistema; não é necessária uma permissão geral de armazenamento para escolher uma pasta." to "Only audio files inside these folders will appear in your library. Android opens its own folder picker; no broad storage permission is needed for selecting a folder.",
        "adicionar pasta" to "add folder",
        "nenhuma pasta selecionada." to "no folders selected.",
        "remover" to "remove",
        "Mantém pelo menos uma pasta selecionada." to "Keep at least one folder selected.",
        "verde" to "green",
        "amarelo" to "yellow",
        "laranja" to "orange",
        "vermelho" to "red",
        "sem playlists. cria uma aqui, ou escolhe faixas numa pasta (selecionar > +playlist)." to "no playlists yet. Create one here, or select tracks in a folder (select > +playlist).",
        "sem resultados. Experimenta outro título ou artista." to "no results. Try another title or artist.",
        "não encontrada." to "not found.",
        "encontrada: sincronizada e normal." to "found: synced and plain.",
        "encontrada: sincronizada." to "found: synced.",
        "encontrada: normal." to "found: plain.",
        "toca num para escolher." to "tap one to choose.",
        "imagem local selecionada" to "local image selected",
        "não foi possível ler a imagem selecionada." to "could not read the selected image.",
        "falhou:" to "failed:",
        "erro ao guardar:" to "save error:",
        "guardado." to "saved.",
        "a guardar..." to "saving...",
        "letra não encontrada." to "lyrics not found.",
        "sem letra. abre [tags] para procurar online." to "no lyrics. Open [tags] to search online.",
        "roda de cores" to "colour wheel",
        "mais claro" to "lighter",
        "mais escuro" to "darker",
        "não foi possível ler o ficheiro" to "could not read the file",
        "não foi possível escrever no ficheiro" to "could not write the file",
        "não foram selecionados campos para alterar" to "no fields were selected for editing",
        "estatísticas" to "stats",
        "fila de reprodução" to "playback queue",
        "a fila está vazia. escolhe uma faixa e usa [tocar a seguir]." to "the queue is empty. Choose a track and use [play next].",
        "a ordem pode ser alterada enquanto toca." to "you can reorder while playback continues.",
        "adicionar à fila" to "add to queue",
        "tocar a seguir" to "play next",
        "mover para cima" to "move up",
        "mover para baixo" to "move down",
        "minutos ouvidos" to "minutes listened",
        "mais ouvidos" to "most listened",
        "música mais ouvida" to "most listened track",
        "artista mais ouvido" to "most listened artist",
        "álbum mais ouvido" to "most listened album",
        "pasta mais ouvida" to "most listened folder",
        "playlist mais ouvida" to "most listened playlist",
        "O tempo é contado apenas durante a reprodução. As estatísticas são guardadas neste dispositivo." to "Time is counted only while audio is playing. Statistics are stored on this device.",
        "equalizador" to "equalizer",
        "ligado" to "on",
        "desligado" to "off",
        "bass boost + voz" to "bass boost + voice",
        "realçar voz" to "voice boost",
        "equalizador não disponível neste dispositivo." to "equalizer is not available on this device.",
        "Os ganhos e o número de bandas dependem do equalizador do Android neste dispositivo." to "Gain range and band count depend on this device's Android equalizer."
    )

    val translated = if (english) {
        pairs.firstOrNull { it.first == value }?.second
    } else {
        pairs.firstOrNull { it.second == value }?.first
    }
    var out = translated ?: value

    if (english) {
        out = out
            .replace(Regex("^(\\d+) faixas · (\\d+) pastas$"), "$1 tracks · $2 folders")
            .replace(Regex("^(\\d+) faixas$"), "$1 tracks")
            .replace(Regex("^(\\d+) faixa\\(s\\)$"), "$1 tracks")
            .replace(Regex("^(\\d+) track\\(s\\) · (\\d+) album\\(s\\)$"), "$1 tracks · $2 albums")
            .replace(Regex("^(\\d+) track\\(s\\)$"), "$1 tracks")
            .replace(Regex("^(\\d+) faixas · aleat:(.+) · rep:(.+)$"), "$1 tracks · shuffle:$2 · repeat:$3")
            .replace(Regex("^adicionar (\\d+) faixa\\(s\\)$"), "add $1 track(s)")
            .replace(Regex("^(\\d+) correspondência\\(s\\) de tags\\.$"), "$1 tag match(es).")
            .replace(Regex("^(\\d+) resultado\\(s\\)\\."), "$1 result(s).")
            .replace(Regex("^(\\d+) opção\\(ões\\) encontradas\\.$"), "$1 options found.")
            .replace(Regex("^(\\d+) resultado\\(s\\) encontrado\\(s\\)\\.$"), "$1 results found.")
            .replace(Regex("^\\(em falta\\) (.+)$"), "(missing) $1")
            .replace("aleat:", "shuffle:")
            .replace("rep:", "repeat:")
            .replace("a procurar tags:", "searching tags:")
            .replace("pesquisa de tags falhou:", "tag search failed:")
            .replace("tags selecionadas:", "selected tags:")
            .replace("escolhida:", "selected:")
            .replace("confirma e guarda.", "confirm and save.")
            .replace("a procurar capas:", "searching artwork:")
            .replace("a procurar letra:", "searching lyrics:")
            .replace("pesquisa manual de capa:", "manual artwork search:")
            .replace("pesquisa manual de letra:", "manual lyrics search:")
            .replace("sem resultados para esta pesquisa.", "no results for this search.")
            .replace("sem resultados. Experimenta outro título ou artista.", "no results. Try another title or artist.")
            .replace("a descarregar capa...", "downloading artwork...")
            .replace("capa pronta", "artwork ready")
            .replace("não foi possível ler a imagem selecionada.", "could not read the selected image.")
            .replace("permissão recusada, nada foi guardado.", "permission denied; nothing was saved.")
            .replace("erro ao guardar:", "save error:")
            .replace("imagem local selecionada", "local image selected")
            .replace("guarda para aplicar.", "save to apply.")
            .replace("falhou:", "failed:")
            .replace("não encontrada.", "not found.")
            .replace("encontrada: sincronizada e normal.", "found: synced and plain.")
            .replace("encontrada: sincronizada.", "found: synced.")
            .replace("encontrada: normal.", "found: plain.")
            .replace("toca num para escolher.", "tap one to choose.")
            .replace("as faixas desta pasta (e subpastas) deixam de aparecer na biblioteca. podes desbloquear nas definições.", "tracks in this folder (and subfolders) will no longer appear in the library. You can unblock them in Settings.")
            .replace("as faixas desta pasta deixam de aparecer na biblioteca.", "tracks in this folder will no longer appear in the library.")
            .replace(" será apagada (as músicas não são apagadas).", " will be deleted (the music files will not be deleted).")
            .replace("a carregar letra...", "loading lyrics...")
            .replace("vazia. abre uma pasta na biblioteca e usa selecionar > +playlist.", "empty. Open a folder in the library and use select > +playlist.")
    } else {
        out = out
            .replace(Regex("^(\\d+) tracks · (\\d+) folders$"), "$1 faixas · $2 pastas")
            .replace(Regex("^(\\d+) tracks$"), "$1 faixas")
            .replace(Regex("^(\\d+) albums$"), "$1 álbuns")
            .replace(Regex("^(\\d+) track\\(s\\) · (\\d+) album\\(s\\)$"), "$1 faixas · $2 álbuns")
            .replace(Regex("^(\\d+) track\\(s\\)$"), "$1 faixas")
            .replace(Regex("^(\\d+) tracks · shuffle:(.+) · repeat:(.+)$"), "$1 faixas · aleat:$2 · rep:$3")
            .replace(Regex("^add (\\d+) track\\(s\\)$"), "adicionar $1 faixa(s)")
            .replace(Regex("^\\(missing\\) (.+)$"), "(em falta) $1")
            .replace("shuffle:", "aleat:")
            .replace("repeat:", "rep:")
            .replace("searching tags:", "a procurar tags:")
            .replace("tag search failed:", "pesquisa de tags falhou:")
            .replace("selected tags:", "tags selecionadas:")
            .replace("confirm and save.", "confirma e guarda.")
            .replace("searching artwork:", "a procurar capas:")
            .replace("searching lyrics:", "a procurar letra:")
            .replace("manual artwork search:", "pesquisa manual de capa:")
            .replace("manual lyrics search:", "pesquisa manual de letra:")
            .replace("no results for this search.", "sem resultados para esta pesquisa.")
            .replace("no results. Try another title or artist.", "sem resultados. Experimenta outro título ou artista.")
            .replace("downloading artwork...", "a descarregar capa...")
            .replace("artwork ready", "capa pronta")
            .replace("could not read the selected image.", "não foi possível ler a imagem selecionada.")
            .replace("permission denied; nothing was saved.", "permissão recusada, nada foi guardado.")
            .replace("save error:", "erro ao guardar:")
            .replace("local image selected", "imagem local selecionada")
            .replace("save to apply.", "guarda para aplicar.")
            .replace("failed:", "falhou:")
            .replace("not found.", "não encontrada.")
            .replace("found: synced and plain.", "encontrada: sincronizada e normal.")
            .replace("found: synced.", "encontrada: sincronizada.")
            .replace("found: plain.", "encontrada: normal.")
            .replace("tap one to choose.", "toca num para escolher.")
            .replace("tracks in this folder (and subfolders) will no longer appear in the library. You can unblock them in Settings.", "as faixas desta pasta (e subpastas) deixam de aparecer na biblioteca. podes desbloquear nas definições.")
            .replace("tracks in this folder will no longer appear in the library.", "as faixas desta pasta deixam de aparecer na biblioteca.")
            .replace(" will be deleted (the music files will not be deleted).", " será apagada (as músicas não são apagadas).")
            .replace("loading lyrics...", "a carregar letra...")
            .replace("empty. Open a folder in the library and use select > +playlist.", "vazia. abre uma pasta na biblioteca e usa selecionar > +playlist.")
    }

    return when {
        bracketed -> "[$out]"
        marked -> marker + out
        else -> out
    }
}
