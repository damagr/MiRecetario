package com.mirecetario

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.ceil

/** La receta entera en una pantalla horizontal, para cocinar sin desplazarse ni que se apague. */
@Composable
fun CardScreen(recipe: Recipe, onBack: () -> Unit) {
    val activity = LocalActivity.current
    val view = LocalView.current
    BackHandler(onBack = onBack)
    DisposableEffect(activity) {
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            // Al girar, Android recrea la pantalla: solo se restaura al salir de la tarjeta.
            if (activity?.isChangingConfigurations == false) {
                bars?.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val swatch = swatchOf(recipe)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(8.dp)) {
            Surface(color = swatch.background, contentColor = swatch.content) {
                Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack, Modifier.size(40.dp)) { Icon(painterResource(R.drawable.ic_back), "Volver") }
                    Text(
                        recipe.title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(recipe.servings, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
            CardBody(recipe, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun CardBody(recipe: Recipe, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val base = MaterialTheme.typography.bodyLarge
    val accent = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outline
    var openStep by remember { mutableStateOf<String?>(null) }
    openStep?.let { step ->
        AlertDialog(
            onDismissRequest = { openStep = null },
            text = { Text(step, Modifier.verticalScroll(rememberScrollState()), style = base) },
            confirmButton = { TextButton({ openStep = null }) { Text("Cerrar") } },
        )
    }
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val card = remember(recipe, width, height, density, base, accent) {
            val padding = with(density) { CELL_PADDING.roundToPx() }
            layoutCard(recipe, width, height) { size -> CellText(measurer, base.copy(fontSize = size.sp, lineHeight = (size * 1.25f).sp), padding, accent) }
        }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            with(density) {
                Box(Modifier.size(width.toDp(), card.height.toDp()).border(1.dp, line)) {
                    card.blocks.forEach { block ->
                        Box(
                            Modifier.offset { IntOffset(block.x, block.y) }.size(block.width.toDp(), block.height.toDp())
                                .border(0.5.dp, line)
                                .clickable(enabled = block.step != null, onClickLabel = "Ver el paso completo") { openStep = block.step }
                                .padding(CELL_PADDING),
                            contentAlignment = if (block.centered) Alignment.Center else Alignment.CenterStart,
                        ) { Text(block.text, textAlign = if (block.centered) TextAlign.Center else null, style = card.style) }
                    }
                }
            }
        }
    }
}

private val CELL_PADDING = 5.dp

/** De mayor a menor: se usa la primera letra con la que cabe todo. */
private val FONT_SIZES = listOf(18, 17, 16, 15, 14, 13, 12, 11)

private class Block(val x: Int, val y: Int, val width: Int, val height: Int, val text: AnnotatedString, val centered: Boolean = false, val step: String? = null)

private class CardLayout(val height: Int, val style: TextStyle, val blocks: List<Block>)

/** Mide y da formato a los textos con un tamaño de letra concreto. */
private class CellText(private val measurer: TextMeasurer, val style: TextStyle, private val padding: Int, private val accent: Color) {
    fun step(number: Int, text: String) = buildAnnotatedString {
        withStyle(SpanStyle(color = accent, fontFamily = Display)) { append("$number ") }
        append(text)
    }

    /** La acción y, debajo, su temperatura y su tiempo. */
    fun action(cell: StepCell) = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(cell.label) }
        if (cell.detail.isNotEmpty()) withStyle(SpanStyle(color = accent)) { append("\n" + cell.detail) }
    }

    fun ingredient(ingredient: Ingredient) = buildAnnotatedString {
        val name = ingredient.name.replaceFirstChar { it.uppercase() }
        val bold = SpanStyle(color = accent, fontWeight = FontWeight.Bold)
        when {
            ingredient.quantity.isEmpty() -> append(name)
            // «Sal al gusto», pero «200 g harina».
            ingredient.quantity.first().isLetter() && ingredient.name.first().isUpperCase() -> {
                append("$name ")
                withStyle(bold) { append(ingredient.quantity) }
            }
            else -> {
                withStyle(bold) { append(ingredient.quantity) }
                append(" ${ingredient.name}")
            }
        }
    }

    fun height(text: AnnotatedString, width: Int) =
        measurer.measure(text, style, constraints = Constraints(maxWidth = (width - 2 * padding).coerceAtLeast(1))).size.height + 2 * padding

    /** Ancho de la palabra más larga, para no partirla. */
    fun minWidth(text: AnnotatedString) =
        ceil(measurer.measure(text, style).multiParagraph.minIntrinsicWidth).toInt() + 1 + 2 * padding

    fun fullWidth(text: AnnotatedString) = measurer.measure(text, style).size.width + 1 + 2 * padding
}

private fun layoutCard(recipe: Recipe, width: Int, height: Int, textOf: (Int) -> CellText): CardLayout {
    val texts = FONT_SIZES.asSequence().map(textOf)
    val table = recipeTable(recipe)
    return table?.let { texts.firstNotNullOfOrNull { text -> layoutTable(it, width, height, text) } }
        ?: texts.map { layoutList(recipe, width, it) }.firstOrNull { it.height <= height }
        // Ni con la letra mínima: antes que hacerla ilegible, se deja desplazar.
        ?: layoutList(recipe, width, textOf(FONT_SIZES.last()))
}

private fun ingredientsWidth(ingredients: List<AnnotatedString>, width: Int, text: CellText) =
    maxOf(ingredients.maxOf(text::minWidth), minOf(ingredients.maxOf(text::fullWidth), width * 3 / 10))

/** null si no cabe. */
private fun layoutTable(table: RecipeTable, width: Int, height: Int, text: CellText): CardLayout? {
    val ingredients = table.ingredients.map(text::ingredient)
    val steps = table.cells.map(text::action)

    // Cada columna tiene al menos el ancho de su palabra más larga; el resto se reparte según lo que haya que escribir.
    val first = ingredientsWidth(ingredients, width, text)
    val minimum = IntArray(table.columns)
    val weight = FloatArray(table.columns)
    table.cells.forEachIndexed { i, cell ->
        minimum[cell.column] = maxOf(minimum[cell.column], text.minWidth(steps[i]))
        weight[cell.column] = maxOf(weight[cell.column], steps[i].length.toFloat() / cell.rowCount / (cell.endColumn - cell.column))
    }
    val spare = width - first - minimum.sum()
    if (spare < 0) return null
    val x = IntArray(table.columns + 1)
    x[0] = first
    for (c in 0 until table.columns) x[c + 1] = x[c] + minimum[c] + (spare * weight[c] / weight.sum()).toInt()
    x[table.columns] = width

    val before = table.before.map(::AnnotatedString)
    val beforeHeights = before.map { text.height(it, width) }
    val top = beforeHeights.sum()

    val rows = IntArray(ingredients.size) { text.height(ingredients[it], first) }
    // De los pasos con menos filas a los que tienen más, se da altura a las filas donde el texto no cabe.
    table.cells.indices.sortedBy { table.cells[it].rowCount }.forEach { i ->
        val cell = table.cells[i]
        val range = cell.firstRow until cell.firstRow + cell.rowCount
        val missing = text.height(steps[i], x[cell.endColumn] - x[cell.column]) - range.sumOf { rows[it] }
        if (missing > 0) range.forEach { rows[it] += (missing + cell.rowCount - 1) / cell.rowCount }
    }
    val free = height - top - rows.sum()
    if (free < 0) return null
    rows.indices.forEach { rows[it] += free / rows.size }

    val y = rows.runningFold(top) { sum, row -> sum + row }
    val beforeY = beforeHeights.runningFold(0) { sum, row -> sum + row }
    return CardLayout(
        y.last(),
        text.style,
        before.mapIndexed { i, step -> Block(0, beforeY[i], width, beforeHeights[i], step, centered = true) } +
            ingredients.mapIndexed { i, it -> Block(0, y[i], first, rows[i], it) } +
            table.cells.mapIndexed { i, cell ->
                val end = y[cell.firstRow + cell.rowCount]
                Block(x[cell.column], y[cell.firstRow], x[cell.endColumn] - x[cell.column], end - y[cell.firstRow], steps[i], centered = true, step = cell.step)
            },
    )
}

/** Ingredientes a la izquierda y pasos en dos columnas. Puede salir más alta que la pantalla. */
private fun layoutList(recipe: Recipe, width: Int, text: CellText): CardLayout {
    val ingredients = recipe.ingredients.lines().filter { it.isNotBlank() }.map { text.ingredient(parseIngredient(it)) }
    val steps = recipe.steps.lines().filter { it.isNotBlank() }.mapIndexed { i, step -> text.step(i + 1, step) }
    val blocks = mutableListOf<Block>()
    fun column(x: Int, width: Int, texts: List<AnnotatedString>): Int {
        var y = 0
        texts.forEach {
            val h = text.height(it, width)
            blocks += Block(x, y, width, h, it)
            y += h
        }
        return y
    }

    val first = if (ingredients.isEmpty()) 0 else ingredientsWidth(ingredients, width, text)
    val half = (width - first) / 2
    val heights = steps.map { text.height(it, half) }
    // El corte que deja las dos columnas más igualadas.
    val split = (0..steps.size).minBy { maxOf(heights.take(it).sum(), heights.drop(it).sum()) }
    val total = maxOf(
        column(0, first, ingredients),
        column(first, half, steps.take(split)),
        column(first + half, half, steps.drop(split)),
    )
    return CardLayout(total, text.style, blocks)
}
