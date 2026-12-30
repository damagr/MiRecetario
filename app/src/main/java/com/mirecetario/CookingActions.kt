package com.mirecetario

import java.text.Normalizer

/** Parte de un paso con una o varias acciones seguidas. [text] es el trozo original. */
data class Action(val text: String, val verbs: List<String>, val sentence: Int) {
    val isSetup get() = verbs.any { it in SETUP } && SETUP_TARGET.containsMatchIn(plain(text))
    /** Preparan un ingrediente por su cuenta, sin juntarlo todavía con los demás. */
    val isPrep get() = verbs.isNotEmpty() && verbs.all { it in PREP }

    /** «Añadir los huevos y mezclar» se resume en «mezclar». */
    val label get() = verbs.distinct().let { all -> all.filter { it !in GENERIC }.ifEmpty { all.take(1) } }
        .joinToString(", ").ifEmpty { text.trim(' ', ',', '.').let { if (it.length > 40) it.take(39).substringBeforeLast(' ') + "…" else it } }

    /** Temperatura, fuego y tiempo; al cortar, también la forma. */
    val detail: String get() {
        val plain = plain(text)
        val regexes = if (verbs.any { it in CUTTING }) DETAILS + CUT else DETAILS
        return regexes.flatMap { regex -> regex.findAll(plain) }.map {
            val found = text.substring(it.range).replace(Regex("minutos?"), "min").trim()
            // «Entre 45 minutos y una hora» no es una suma.
            if (plain.substring(0, it.range.first).endsWith("entre ")) found.replaceFirst(" y ", " a ") else found
        }.distinct().joinToString("\n")
    }
}

private val SETUP = setOf("precalentar", "engrasar", "enharinar", "untar", "forrar")
private val SETUP_TARGET = Regex("""\b(?:horno|moldes?|bandejas?|fuente|papel)\b""")
private val GENERIC = setOf("añadir", "incorporar", "agregar", "echar", "poner", "reservar", "probar")
private val PREP = setOf(
    "pelar", "picar", "cortar", "trocear", "rallar", "laminar", "lavar", "limpiar", "remojar", "escurrir", "derretir", "batir", "montar",
    "tamizar", "triturar", "machacar", "exprimir", "secar", "separar", "reservar",
)

/** Las formas irregulares van detrás del infinitivo; las regulares se generan. */
private val VERBS = """
    precalentar precalienta precaliente; engrasar; enharinar; untar; forrar; añadir; incorporar; agregar; echar; poner pon ponga; reservar;
    probar prueba pruebe; pelar; picar; cortar; trocear; rallar; laminar; lavar; limpiar; remojar remojo; escurrir; derretir derrite derrita;
    batir; montar; tamizar; triturar; machacar; exprimir; secar; separar; mezclar; remover remueve remueva; amasar; ligar; unir; juntar;
    calentar calienta caliente; cocer cuece cueza; cocinar; hervir hierve hierva ebullicion; hornear; asar; freír frie; sofreír sofrie sofria;
    pochar; rehogar; saltear; dorar; tostar tuesta tueste; sellar; marcar; guisar; gratinar; caramelizar; flambear; reducir reduzca; espesar;
    espumar; colar cuela cuele; verter vierte vierta; cubrir; tapar; rellenar; extender extiende extienda; estirar; enrollar; formar; doblar;
    pintar; rebozar; empanar; marinar; macerar; adobar; aliñar; salar; salpimentar salpimienta salpimiente; sazonar; condimentar; rectificar;
    espolvorear; regar riega riegue; bañar; decorar; adornar; emplatar; servir sirve sirva; reposar; enfriar; templar; levar; fermentar;
    congelar; refrigerar; desmoldar; retirar; voltear; aplastar; disolver disuelve disuelva; diluir; emulsionar; fundir; hidratar
"""

private val FORMS: Map<String, String> = VERBS.split(";").flatMap { entry ->
    val all = entry.trim().split(Regex("""\s+"""))
    val infinitive = plain(all.first())
    val root = infinitive.dropLast(2)
    val regular = when {
        infinitive.endsWith("ar") -> listOf("amos", "a", "an") + listOf("e", "en")
        infinitive.endsWith("er") -> listOf("emos", "e", "en", "a", "an")
        else -> listOf("imos", "e", "en", "a", "an")
    }.map { ending ->
        // picar -> pique, agregar -> agregue, tamizar -> tamice
        if (infinitive.endsWith("ar") && ending.startsWith("e")) {
            when (root.last()) {
                'c' -> root.dropLast(1) + "qu"
                'g' -> root + "u"
                'z' -> root.dropLast(1) + "c"
                else -> root
            } + ending
        } else root + ending
    }
    (regular + infinitive + all.drop(1)).map { it to all.first() }
}.toMap() - "una" // «una hora» no es «unir»

/** Delante de «mezcla» o «tapa» indican que es un nombre y no una acción. */
private val ARTICLES = setOf("la", "el", "las", "los", "una", "un", "de", "del", "esta", "nuestra", "otra", "con")

/** Lo que sigue no es una acción del paso: «sin remover», «hasta espesar», «antes de servir». */
private val SUBORDINATE = setOf("sin", "para", "hasta", "antes", "despues", "tras", "mientras", "no", "si", "cuando", "al")

private const val NUM = """(?:\d+(?:[.,/]\d+)?|una?|media|dos|tres)"""
private const val TIME_UNIT = """(?:min(?:uto)?s?|h(?:ora)?s?|segundos?|dias?)\b"""
private val DETAILS = listOf(
    Regex("""\d+\s*(?:(?:a|-|–)\s*\d+\s*)?(?:[º°]\s*c?\b|[º°]|grados)"""),
    Regex("""\bfuego (?:muy )?(?:medio[- ](?:alto|bajo)|lento|suave|medio|fuerte|alto|bajo|vivo)\b"""),
    Regex("""\b$NUM\s*(?:(?:a|o|y|-|–)\s*$NUM\s*)?$TIME_UNIT(?:\s*(?:y|a|o)\s*$NUM(?:\s*$TIME_UNIT)?)?"""),
)
private val CUT = Regex("""\ben (?:rodajas|dados|daditos|cubos|tiras|juliana|trozos|laminas|cuartos|aros)\b""")
private val CUTTING = setOf("cortar", "picar", "trocear", "laminar")

private val SENTENCE_END = Regex("""[.;:](?=\s|$)""")
private val WORD = Regex("""\p{L}+""")

/** Minúsculas y sin tildes. Conserva la longitud de los textos normalizados en NFC. */
fun plain(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{Mn}"""), "")

private fun verb(word: String) = FORMS[word] ?: FORMS[word.replace(Regex("""l[aeo]s?$"""), "")]

/** Divide un paso en acciones: «Derretir la mantequilla y mezclar con el azúcar» son dos. */
fun actionsOf(step: String): List<Action> {
    val raw = Normalizer.normalize(step, Normalizer.Form.NFC)
    val text = plain(raw)
    val actions = mutableListOf<Action>()
    var start = 0
    val ends = SENTENCE_END.findAll(text).map { it.range.last + 1 }.toList() + text.length
    ends.distinct().forEachIndexed { sentence, end ->
        val found = WORD.findAll(text.substring(start, end)).toList().let { words ->
            words.mapIndexedNotNull { i, word ->
                val name = verb(word.value) ?: return@mapIndexedNotNull null
                val position = start + word.range.first
                val clause = text.substring(start, position).substringAfterLast(',')
                val previous = WORD.findAll(clause).map { it.value }.toList()
                val isNoun = word.value.last() in "ae" && words.getOrNull(i - 1)?.value in ARTICLES
                if (isNoun || previous.takeLast(3).any { it in SUBORDINATE }) null else position to name
            }
        }
        // Lo que hay antes del primer verbo de la frase va con él.
        val starts = listOf(start) + found.drop(1).map { it.first } + end
        starts.zipWithNext().forEachIndexed { i, (from, to) ->
            val part = raw.substring(from, to)
            if (part.any { it.isLetterOrDigit() }) actions += Action(part, listOfNotNull(found.getOrNull(i)?.second), sentence)
        }
        start = end
    }
    return actions
}
