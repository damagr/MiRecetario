package com.mirecetario

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeTableTest {
    private fun table(ingredients: String, steps: String) = recipeTable(Recipe(ingredients = ingredients, steps = steps))

    /** Número de paso -> columnas y nombres de los ingredientes que abarca. */
    private fun RecipeTable.summary() = cells.map { cell ->
        val names = ingredients.subList(cell.firstRow, cell.firstRow + cell.rowCount).map { it.name }
        Triple(cell.number, cell.column to cell.endColumn, names)
    }

    @Test
    fun vaSumandoIngredientes() {
        val table = table(
            "2 huevos\n115 g de mantequilla\n200 g de azúcar\n1 cucharadita de extracto de vainilla\n80 g de harina",
            "Precalentar el horno a 170 ºC.\nDerretir la mantequilla.\nMezclar con el azúcar y la vainilla.\n" +
                "Añadir los huevos.\nIncorporar la harina.\nHornear 30 minutos.",
        )!!
        assertEquals(listOf("Precalentar el horno a 170 ºC."), table.before)
        assertEquals(5, table.columns)
        val order = listOf("mantequilla", "azúcar", "extracto de vainilla", "huevos", "harina")
        assertEquals(order, table.ingredients.map { it.name })
        assertEquals(
            listOf(1, 3, 4, 5, 5).mapIndexed { i, rows -> Triple(i + 2, i to i + 1, order.take(rows)) },
            table.summary(),
        )
    }

    @Test
    fun separaLoQueSeHaceAparte() {
        val table = table(
            "3 huevos\n100 g de azúcar\n200 g de harina\n1 sobre de levadura",
            "Batir los huevos.\nAñadir el azúcar.\nEn otro bol, mezclar la harina y la levadura.\nJuntar las dos mezclas.\nHornear.",
        )!!
        assertEquals(
            listOf(
                Triple(1, 0 to 1, listOf("huevos")),
                Triple(2, 1 to 2, listOf("huevos", "azúcar")),
                Triple(3, 0 to 2, listOf("harina", "levadura")),
                Triple(4, 2 to 3, listOf("huevos", "azúcar", "harina", "levadura")),
                Triple(5, 3 to 4, listOf("huevos", "azúcar", "harina", "levadura")),
            ),
            table.summary(),
        )
    }

    @Test
    fun distingueIngredientesParecidos() {
        val table = table("1 vaso de leche\n1 bote de leche condensada", "Calentar la leche condensada.\nAñadir la leche.")!!
        assertEquals(listOf("leche condensada", "leche"), table.ingredients.map { it.name })
        assertEquals(listOf(1, 2), table.cells.map { it.rowCount })
    }

    @Test
    fun dejaAlFinalLoQueNoSeNombra() {
        val table = table("Perejil\n2 tomates\n1 limón", "Cortar el tomate.\nAliñar con limones.")!!
        assertEquals(listOf("tomates", "limón", "Perejil"), table.ingredients.map { it.name })
        assertEquals(2, table.cells.last().rowCount)
    }

    @Test
    fun sinIngredientesReconociblesNoHayTabla() {
        assertNull(table("2 tomates\nsal", "Mezclar bien.\nServir."))
        assertNull(table("2 tomates", ""))
    }
}
