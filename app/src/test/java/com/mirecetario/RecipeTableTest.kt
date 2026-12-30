package com.mirecetario

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeTableTest {
    private fun table(ingredients: String, steps: String) = recipeTable(Recipe(ingredients = ingredients, steps = steps))

    /** «acción | detalle | columnas | ingredientes» */
    private fun RecipeTable.summary() = cells.map { cell ->
        val names = ingredients.subList(cell.firstRow, cell.firstRow + cell.rowCount).joinToString { it.name }
        "${cell.label} | ${cell.detail.replace("\n", ", ")} | ${cell.column}-${cell.endColumn} | $names"
    }

    @Test
    fun resumeLosPasosEnAcciones() {
        val table = table(
            "2 huevos\n115 g de mantequilla\n200 g de azúcar\n1 cucharadita de extracto de vainilla\n80 g de harina",
            "Engrasar y enharinar un molde con mantequilla.\nPrecalentar el horno a 170 ºC.\n" +
                "Derretir la mantequilla y mezclar con el azúcar y la vainilla.\n" +
                "Añadir los huevos y mezclar.\nIncorporar la harina.\nHornear a 170 ºC de 30 a 40 minutos.",
        )!!
        assertEquals(listOf("Engrasar y enharinar un molde con mantequilla", "Precalentar el horno a 170 ºC"), table.before)
        assertEquals(
            listOf(
                "derretir |  | 0-1 | mantequilla",
                "mezclar |  | 1-2 | mantequilla, azúcar, extracto de vainilla",
                "mezclar |  | 2-3 | mantequilla, azúcar, extracto de vainilla, huevos",
                "incorporar |  | 3-4 | mantequilla, azúcar, extracto de vainilla, huevos, harina",
                "hornear | 170 ºC, 30 a 40 min | 4-5 | mantequilla, azúcar, extracto de vainilla, huevos, harina",
            ),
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
                "batir |  | 0-1 | huevos",
                "añadir |  | 1-2 | huevos, azúcar",
                "mezclar |  | 0-2 | harina, levadura",
                "juntar |  | 2-3 | huevos, azúcar, harina, levadura",
                "hornear |  | 3-4 | huevos, azúcar, harina, levadura",
            ),
            table.summary(),
        )
    }

    @Test
    fun recuperaLoReservado() {
        val table = table(
            "500 g de carne\n1 cebolla\n2 tomates\nAceite",
            "Doramos la carne en el aceite y reservamos.\nPelamos y picamos la cebolla. La pochamos a fuego lento 15 minutos sin remover.\n" +
                "Cortamos el tomate en dados y lo añadimos.\nAñadimos la carne y cocemos una hora.",
        )!!
        assertEquals(
            listOf(
                "dorar |  | 0-2 | carne, Aceite",
                "pelar, picar, pochar | fuego lento, 15 min | 0-1 | cebolla",
                "cortar | en dados | 1-2 | cebolla, tomates",
                "cocer | una hora | 2-3 | carne, Aceite, cebolla, tomates",
            ),
            table.summary(),
        )
    }

    @Test
    fun reconoceVerbosYNoNombres() {
        fun verbs(step: String) = actionsOf(step).flatMap { it.verbs }
        assertEquals(listOf("verter"), verbs("Vierte la mezcla en la olla y no la cubras con la tapa"))
        assertEquals(listOf("mezclar", "picar", "agregar"), verbs("Mézclalo todo, pique el ajo y agréguelo"))
        assertEquals(listOf("hervir"), verbs("Lleva el agua a ebullición antes de servir"))
        assertEquals(emptyList<String>(), verbs("Con agua fría"))
    }

    @Test
    fun resumeTiemposYCortes() {
        fun detail(step: String) = actionsOf(step).single().detail
        assertEquals("fuego lento\n45 min a una hora", detail("Cocemos a fuego lento entre 45 minutos y una hora"))
        assertEquals("1 hora y 30 min", detail("Hornear 1 hora y 30 minutos"))
        assertEquals("en rodajas", detail("Cortar la zanahoria en rodajas"))
        assertEquals("10 min", detail("Cocinar la zanahoria en rodajas 10 minutos"))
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
