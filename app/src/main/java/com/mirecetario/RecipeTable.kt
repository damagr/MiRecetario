package com.mirecetario

import java.text.Normalizer

/** Un paso de la tabla: abarca [rowCount] ingredientes y las columnas desde [column] hasta [endColumn] (sin incluirla). */
data class StepCell(val number: Int, val text: String, val column: Int, val endColumn: Int, val firstRow: Int, val rowCount: Int)

/** [before] son los pasos previos a usar ingredientes, como precalentar el horno. */
data class RecipeTable(
    val ingredients: List<Ingredient>,
    val before: List<String>,
    val cells: List<StepCell>,
    val columns: Int,
)

/** Ingredientes que ya van juntos, con los pasos que se les han aplicado. */
private class Group(val rows: List<Int>, val steps: List<Node>) {
    val column get() = steps.lastOrNull()?.let { it.column + 1 } ?: 0
}

private class Node(val number: Int, val text: String, val column: Int, val rows: List<Int>, var endColumn: Int = column + 1)

private val SEPARATELY = Regex("""\b(?:aparte|por separado|en otr[oa]|mientras|por otro lado)\b""")
private val EVERYTHING = Regex("""\b(?:todo|ambas|ambos|las dos|los dos|junt[ao]s?|juntar|juntamos)\b""")
private val THE_REST = Regex("""\b(?:tod[oa]s l[oa]s|resto de(?: los)?|demas) ingredientes\b""")

/** Palabras que no identifican al ingrediente: en «extracto de vainilla» interesa «vainilla». */
private val FILLER = setOf(
    "del", "las", "los", "una", "uno", "unos", "unas", "para", "con", "sin", "extracto", "esencia", "zumo", "jugo", "ralladura",
    "diente", "hoja", "rama", "pizca", "chorro", "puñado", "filete", "trozo", "lata", "bote", "sobre", "taza", "cucharada", "cucharadita",
    "grande", "mediano", "mediana", "pequeño", "pequeña", "buen", "buena", "poco",
).map(::stem).toSet()

private fun words(text: String) = plain(text).split(Regex("""[^\p{L}]+""")).filter { it.length >= 3 }.map(::stem)

private fun plain(text: String) =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{Mn}"""), "")

/** Iguala singular y plural: «limones» y «limón», «huevos» y «huevo», «tomates» y «tomate». */
private fun stem(word: String) = plain(word).removeSuffix("s").let { if (it.length > 4) it.removeSuffix("e") else it }

/** Ingredientes que nombra el paso, por su palabra principal. */
private fun mentioned(step: String, names: List<List<String>>): Set<Int> {
    val text = words(step).toSet()
    fun names(word: String) = word in text || word == "huevo" && ("yema" in text || "clara" in text)
    return names.indices.filter { row -> names[row].firstOrNull()?.let(::names) == true }
        .groupBy { names[it].first() }.values
        // «Leche condensada» no debe marcar también «leche».
        .flatMap { same -> same.filter { row -> names[row].drop(1).any { it in text } }.ifEmpty { same } }
        .toSet()
}

/**
 * Coloca la receta en una tabla: los ingredientes en filas y los pasos avanzando hacia la derecha, cada uno junto a los
 * ingredientes que ya lleva. Devuelve null si los pasos nombran tan pocos ingredientes que la tabla no aclararía nada.
 */
fun recipeTable(recipe: Recipe): RecipeTable? {
    val ingredients = recipe.ingredients.lines().filter { it.isNotBlank() }.map(::parseIngredient)
    val steps = recipe.steps.lines().filter { it.isNotBlank() }
    val names = ingredients.map { ingredient -> words(ingredient.name).filter { it !in FILLER } }

    val before = mutableListOf<String>()
    val nodes = mutableListOf<Node>()
    val groups = mutableListOf<Group>() // el último es con el que se está trabajando
    steps.forEachIndexed { index, step ->
        val text = plain(step)
        val used = groups.flatMap { it.rows }.toSet()
        val rows = if (THE_REST.containsMatchIn(text)) ingredients.indices - used else mentioned(step, names)
        val new = rows.filter { it !in used }
        if (groups.isEmpty() && new.isEmpty()) {
            before += step
            return@forEachIndexed
        }
        val joined = when {
            index == steps.lastIndex || EVERYTHING.containsMatchIn(text) -> groups.toList()
            new.isNotEmpty() && new.size == rows.size && SEPARATELY.containsMatchIn(text) -> emptyList()
            else -> groups.filter { group -> group.rows.any { it in rows } }.ifEmpty { groups.takeLast(1) }
        }
        val column = joined.maxOfOrNull { it.column } ?: 0
        joined.forEach { it.steps.last().endColumn = column }
        val node = Node(index + 1, step, column, joined.flatMap { it.rows } + new)
        nodes += node
        groups -= joined.toSet()
        groups += Group(node.rows, joined.flatMap { it.steps } + node)
    }

    val placed = groups.flatMap { it.rows }
    if (placed.isEmpty() || placed.size * 2 < ingredients.size) return null
    val columns = groups.maxOf { it.column }
    groups.forEach { it.steps.last().endColumn = columns }
    // Agrupadas así, las filas de cada paso siempre quedan seguidas.
    val order = placed + (ingredients.indices - placed.toSet())
    return RecipeTable(
        order.map { ingredients[it] },
        before,
        nodes.map { StepCell(it.number, it.text, it.column, it.endColumn, order.indexOf(it.rows.first()), it.rows.size) },
        columns,
    )
}
