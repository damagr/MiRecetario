package com.mirecetario

/**
 * Una acción de la tabla: abarca [rowCount] ingredientes y las columnas desde [column] hasta [endColumn] (sin incluirla).
 * [step] es el paso completo del que sale.
 */
data class StepCell(
    val label: String,
    val detail: String,
    val step: String,
    val column: Int,
    val endColumn: Int,
    val firstRow: Int,
    val rowCount: Int,
)

/** [before] es lo que se prepara antes de usar los ingredientes, como el horno y el molde. */
data class RecipeTable(
    val ingredients: List<Ingredient>,
    val before: List<String>,
    val cells: List<StepCell>,
    val columns: Int,
)

/** Ingredientes que ya van juntos, con las acciones que se les han aplicado. */
private class Group(val rows: List<Int>, val nodes: List<Node>, val reserved: Boolean) {
    val column get() = nodes.last().column + 1
}

private class Node(val action: Action, val step: String, val column: Int, val rows: List<Int>, var endColumn: Int = column + 1)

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

private fun List<Action>.join() = Action(joinToString("") { it.text }, flatMap { it.verbs }, last().sentence)

/** Junta las acciones seguidas que se hacen con los mismos ingredientes: «pelar y picar la cebolla». */
private fun group(actions: List<Action>, names: List<List<String>>): List<Action> {
    val result = mutableListOf<Action>()
    val seen = mutableSetOf<Int>()
    for (action in actions) {
        val previous = result.lastOrNull()
        val uses = mentioned(action.text, names) + if (THE_REST.containsMatchIn(plain(action.text))) names.indices.toSet() else emptySet()
        val sameSentence = previous?.sentence == action.sentence
        val joins = previous != null && when {
            previous.isSetup -> action.verbs.isEmpty() || listOf(previous, action).join().let { sameSentence && action.isSetup && it.isSetup }
            // «Engrasar y enharinar un molde», «pelar y picar la cebolla»
            seen.isEmpty() && sameSentence -> true
            action.isSetup -> false
            else -> seen.containsAll(uses)
        }
        if (joins) {
            result[result.lastIndex] = listOf(previous!!, action).join()
        } else {
            result += action
            seen.clear()
        }
        seen += uses
    }
    return result
}

/**
 * Coloca la receta en una tabla por niveles: cada ingrediente con su cantidad y, hacia la derecha, qué se hace con él y con
 * cuáles se va juntando. Devuelve null si los pasos nombran tan pocos ingredientes que la tabla no aclararía nada.
 */
fun recipeTable(recipe: Recipe): RecipeTable? {
    val ingredients = recipe.ingredients.lines().filter { it.isNotBlank() }.map(::parseIngredient)
    val names = ingredients.map { ingredient -> words(ingredient.name).filter { it !in FILLER } }
    val actions = recipe.steps.lines().filter { it.isNotBlank() }
        .flatMap { step -> group(actionsOf(step), names).map { it to step } }

    val before = mutableListOf<String>()
    val nodes = mutableListOf<Node>()
    val groups = mutableListOf<Group>() // el último es con el que se está trabajando
    actions.forEachIndexed { index, (action, step) ->
        val text = plain(action.text)
        val used = groups.flatMap { it.rows }.toSet()
        val rows = when {
            action.isSetup -> emptySet()
            THE_REST.containsMatchIn(text) -> ingredients.indices - used
            else -> mentioned(action.text, names)
        }
        val new = rows.filter { it !in used }
        if (action.isSetup || groups.isEmpty() && new.isEmpty()) {
            before += action.text.trim(' ', ',', '.').removeSuffix(" y")
            return@forEachIndexed
        }
        val current = groups.lastOrNull()
        val mentionedGroups = groups.filter { group -> group.rows.any { it in rows } }
        val onlyNew = new.isNotEmpty() && mentionedGroups.isEmpty()
        val joined = when {
            index == actions.lastIndex -> groups.toList()
            onlyNew && (action.isPrep || current?.reserved == true || SEPARATELY.containsMatchIn(text)) -> emptyList()
            EVERYTHING.containsMatchIn(text) -> groups.filter { !it.reserved || it in mentionedGroups }.ifEmpty { listOfNotNull(current) }
            action.isPrep && mentionedGroups.isNotEmpty() -> mentionedGroups
            // Lo que se había preparado aparte se añade a lo que se está cocinando.
            else -> groups.filter { it in mentionedGroups || it === current && !(it.reserved && mentionedGroups.isNotEmpty()) }
        }
        val column = joined.maxOfOrNull { it.column } ?: 0
        joined.forEach { it.nodes.last().endColumn = column }
        val node = Node(action, step, column, joined.flatMap { it.rows } + new)
        nodes += node
        groups -= joined.toSet()
        groups += Group(node.rows, joined.flatMap { it.nodes } + node, "reservar" in action.verbs)
    }

    val placed = groups.flatMap { it.rows }
    if (placed.isEmpty() || placed.size * 2 < ingredients.size) return null
    val columns = groups.maxOf { it.column }
    groups.forEach { it.nodes.last().endColumn = columns }
    // Agrupadas así, las filas de cada acción siempre quedan seguidas.
    val order = placed + (ingredients.indices - placed.toSet())
    return RecipeTable(
        order.map { ingredients[it] },
        before,
        nodes.map {
            StepCell(it.action.label, it.action.detail, it.step, it.column, it.endColumn, order.indexOf(it.rows.first()), it.rows.size)
        },
        columns,
    )
}
