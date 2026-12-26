package com.mirecetario

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private val INGREDIENTS_HEADING =
    Regex("""^(?:los |lista de )?(?:ingredientes|ingredients|necesitas|necesitamos|qué necesitas)(?!\p{L})""", RegexOption.IGNORE_CASE)

private val STEPS_HEADING = Regex(
    """^(?:la )?(?:elaboraci[oó]n|preparaci[oó]n|modo de|forma de|c[oó]mo (?:se )?(?:hac|prepar)\p{L}*|pasos|paso a paso|""" +
        """instrucciones|procedimiento|instructions|directions|method)(?!\p{L})""",
    RegexOption.IGNORE_CASE,
)

private val SERVINGS = Regex("""\d+(?:\s*[-a]\s*\d+)?\s*(?:personas|raciones|comensales|porciones)""", RegexOption.IGNORE_CASE)

private val STARTS_WITH_NUMBER = Regex("""^[\d½¼¾⅓⅔⅛]""")
private val STEP_NUMBER = Regex("""^\d+\s*(?:[.)]|[ºª](?!\s*C)|[-–]\s)[\s\-–.]*(?=\D)""")
private const val MAX_HEADING_LENGTH = 80

/** Por debajo de esta longitud, los pasos pueden ser un aviso del tipo "míralos en la web". */
private const val MIN_STEPS_LENGTH = 150
/**
 * Extrae la receta de una página web, o null si no encuentra ingredientes.
 *
 * Muchas webs rellenan mal los datos estructurados (ingredientes sin cantidades, pasos vacíos o de relleno),
 * así que se leen todas las fuentes y se elige la más completa para cada parte.
 */
fun parseHtml(doc: Document, url: String): Recipe? {
    val sources = listOfNotNull(fromJsonLd(doc), fromMicrodata(doc), fromHeadings(doc))
    if (sources.isEmpty()) return null
    return Recipe(
        url = url,
        title = sources.firstNotBlank { it.title }.ifBlank { pageTitle(doc) },
        servings = sources.firstNotBlank { it.servings },
        // En caso de empate, maxBy se queda con la primera fuente, que es la más fiable.
        ingredients = sources.maxBy { source ->
            source.ingredients.lines().count { parseIngredient(it).quantity.isNotEmpty() }
        }.ingredients,
        steps = sources.map { it.steps }.let { all -> all.firstOrNull { it.length >= MIN_STEPS_LENGTH } ?: all.maxBy { it.length } },
    )
}

private fun List<Recipe>.firstNotBlank(field: (Recipe) -> String) = map(field).firstOrNull { it.isNotBlank() }.orEmpty()
private fun pageTitle(doc: Document) =
    doc.selectFirst("h1")?.text().orEmpty().ifBlank { doc.title() }

private fun recipeOf(title: String, servings: String, ingredients: List<String>, steps: List<String>): Recipe? {
    if (ingredients.isEmpty()) return null
    return Recipe(
        title = title,
        servings = servings,
        ingredients = ingredients.joinToString("\n"),
        steps = steps.joinToString("\n"),
    )
}

// --- 1. JSON-LD (schema.org/Recipe) ---

private fun fromJsonLd(doc: Document): Recipe? {
    for (script in doc.select("script[type=application/ld+json]")) {
        val json = try {
            JSONTokener(script.data().trim()).nextValue()
        } catch (_: JSONException) {
            continue
        }
        val node = findRecipe(json) ?: continue
        val ingredients = strings(node.opt("recipeIngredient") ?: node.opt("ingredients"))
            // Algunas webs escriben "2count Cebolla" para indicar unidades.
            .map { it.replace(Regex("""(?<=\d)count\b"""), "") }
        val servings = strings(node.opt("recipeYield")).lastOrNull().orEmpty()
        recipeOf(
            title = strings(node.opt("name")).firstOrNull().orEmpty(),
            servings = if (servings.toIntOrNull() != null) "$servings raciones" else servings,
            ingredients = ingredients,
            steps = strings(node.opt("recipeInstructions")),
        )?.let { return it }
    }
    return null
}

private fun findRecipe(json: Any?): JSONObject? = when (json) {
    is JSONArray -> (0 until json.length()).firstNotNullOfOrNull { findRecipe(json.opt(it)) }
    is JSONObject ->
        if ("Recipe" in strings(json.opt("@type"))) json
        else json.keys().asSequence().firstNotNullOfOrNull { findRecipe(json.opt(it)) }
    else -> null
}

/** Aplana textos, listas y pasos (HowToStep / HowToSection) en líneas limpias. */
private fun strings(json: Any?): List<String> = when (json) {
    null, JSONObject.NULL -> emptyList()
    is JSONArray -> (0 until json.length()).flatMap { strings(json.opt(it)) }
    is JSONObject -> strings(json.opt("itemListElement") ?: json.opt("text") ?: json.opt("name"))
    else -> json.toString()
        .replace(Regex("""(?i)<br\s*/?>|</(?:p|li|div)>"""), "\n")
        .lines()
        .map { Jsoup.parse(it).text().replace("**", "").trim() }
        .filter { it.isNotEmpty() }
}

// --- 2. Microdatos (itemprop) ---

private fun fromMicrodata(doc: Document): Recipe? {
    val instructions = doc.select("[itemprop=recipeInstructions]")
    val steps = instructions.select("li, p").ifEmpty { instructions }
    return recipeOf(
        title = doc.selectFirst("[itemtype*=schema.org/Recipe] [itemprop=name]")?.text().orEmpty(),
        servings = doc.selectFirst("[itemprop=recipeYield]")?.text().orEmpty(),
        ingredients = doc.select("[itemprop=recipeIngredient], [itemprop=ingredients]").texts(),
        steps = steps.texts(),
    )
}

private fun List<Element>.texts() = map { it.text().trim() }.filter { it.isNotEmpty() }

// --- 3. Títulos "Ingredientes" / "Preparación" seguidos de listas o párrafos ---

private fun fromHeadings(doc: Document): Recipe? {
    val blocks = doc.body().select("h1, h2, h3, h4, h5, h6, p, li, strong, b, div, span")
    fun headingIndex(regex: Regex, from: Int): Int? =
        (from until blocks.size).firstOrNull {
            val text = blocks[it].text()
            text.length <= MAX_HEADING_LENGTH && regex.containsMatchIn(text)
        }

    val start = headingIndex(INGREDIENTS_HEADING, 0) ?: return null
    val stepsStart = headingIndex(STEPS_HEADING, start + 1)

    val ingredients = blocks.subList(start + 1, stepsStart ?: blocks.size)
        .firstOrNull { it.normalName() == "li" }
        ?.parent()?.children()?.texts().orEmpty()

    val stepBlocks = stepsStart?.let { index ->
        blocks.drop(index + 1)
            .takeWhile { it.normalName() !in setOf("h1", "h2") }
            .filter { it.normalName() == "li" || (it.normalName() == "p" && it.closest("li") == null) }
    }.orEmpty()
    // Solo el bloque del primer paso, para no arrastrar comentarios ni el pie de la web.
    // Si cada paso va en su propia lista, el bloque es el que contiene esas listas.
    val container = stepBlocks.firstOrNull()?.let { first ->
        val parent = first.parent()
        if (first.normalName() == "li" && parent?.childrenSize() == 1) parent.parent() else parent
    }
    val steps = stepBlocks.filter { if (it.normalName() == "p") it.parent() == container else container in it.parents() }
        .texts().map { it.replace(STEP_NUMBER, "") }

    return recipeOf(
        title = "",
        servings = SERVINGS.find(blocks[start].text())?.value.orEmpty(),
        ingredients = ingredients,
        steps = steps,
    )
}

// --- 4. Texto libre (por ejemplo, el pie de una publicación de Instagram) ---

/** Extrae la receta de un texto pegado, o null si no encuentra ingredientes. */
fun parseText(text: String): Recipe? {
    val title = mutableListOf<String>()
    val ingredients = mutableListOf<String>()
    val steps = mutableListOf<String>()
    val hasIngredientsHeading = text.lines().any { INGREDIENTS_HEADING.containsMatchIn(cleanLine(it)) }
    var section = title

    for (raw in text.lines()) {
        val line = cleanLine(raw)
        if (line.isEmpty()) continue
        val isHeading = line.substringBefore(':').length <= MAX_HEADING_LENGTH
        when {
            isHeading && INGREDIENTS_HEADING.containsMatchIn(line) -> {
                section = ingredients
                // "Ingredientes: 200 g de harina, 2 huevos"
                ingredients += line.substringAfter(':', "").split(Regex(""",\s+|;""")).map { it.trim() }
                    .filter { it.isNotEmpty() && !SERVINGS.containsMatchIn(it) }
            }
            isHeading && section !== steps && STEPS_HEADING.containsMatchIn(line) -> {
                section = steps
                line.substringAfter(':', "").trim().takeIf { it.isNotEmpty() }?.let { steps += it }
            }
            // Sin título "Ingredientes", se toman como tales las líneas que empiezan por una cantidad.
            !hasIngredientsHeading && section !== steps &&
                STARTS_WITH_NUMBER.containsMatchIn(line) && !STEP_NUMBER.containsMatchIn(line) -> ingredients += line
            else -> section += if (section === steps) line.replace(STEP_NUMBER, "") else line
        }
    }
    return recipeOf(
        title = title.firstOrNull().orEmpty().take(MAX_HEADING_LENGTH),
        servings = SERVINGS.find(text)?.value.orEmpty(),
        ingredients = ingredients,
        steps = steps,
    )
}

/** Quita hashtags, viñetas y emojis del principio. */
private fun cleanLine(line: String) = line
    .replace(Regex("""#[\p{L}\p{N}_]+"""), "")
    .replace(Regex("""^[^\p{L}\p{N}¿¡(]+"""), "")
    .replace("\uFE0F\u20E3", ".") // "1️⃣" -> "1."
    .trim()
