package com.mirecetario

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParserTest {
    private fun html(body: String) = parseHtml(Jsoup.parse(body), "https://ejemplo.es")

    @Test
    fun separaCantidadYNombre() {
        val cases = mapOf(
            "200 g de harina" to Ingredient("200 g", "harina"),
            "220g Lentejas" to Ingredient("220g", "Lentejas"),
            "1/2 cucharadita de comino" to Ingredient("1/2 cucharadita", "comino"),
            "1 1/2 tazas de leche" to Ingredient("1 1/2 tazas", "leche"),
            "2-3 clavos de olor" to Ingredient("2-3", "clavos de olor"),
            "2 o 3 dientes de ajo" to Ingredient("2 o 3 dientes", "ajo"),
            "3 huevos" to Ingredient("3", "huevos"),
            "1 limón" to Ingredient("1", "limón"),
            "2 granadas" to Ingredient("2", "granadas"),
            "Una cebolla mediana." to Ingredient("Una", "cebolla mediana."),
            "Lentejas, 550 g." to Ingredient("550 g", "Lentejas"),
            "Ajos: 2 dientes." to Ingredient("2 dientes", "Ajos"),
            "Patatas: 2 medianas." to Ingredient("2", "Patatas (medianas)"),
            "Harina (200 g)" to Ingredient("200 g", "Harina"),
            "Sal y pimienta al gusto" to Ingredient("al gusto", "Sal y pimienta"),
            "Aceite de oliva" to Ingredient("", "Aceite de oliva"),
        )
        for ((line, expected) in cases) assertEquals(line, expected, parseIngredient(line))
    }

    @Test
    fun leeJsonLd() {
        val recipe = html(
            """<script type="application/ld+json">{"@graph":[{"@type":"WebPage"},{"@type":["Recipe"],"name":"Sopa &amp; pan",
            "recipeYield":4,"recipeIngredient":["2count Cebolla"," sal"],"recipeInstructions":[{"@type":"HowToSection",
            "name":"Base","itemListElement":[{"@type":"HowToStep","text":"Picar."},{"@type":"HowToStep","text":"Cocer."}]}]}]}</script>""",
        )!!
        assertEquals("Sopa & pan", recipe.title)
        assertEquals("4 raciones", recipe.servings)
        assertEquals("2 Cebolla\nsal", recipe.ingredients)
        assertEquals("Picar.\nCocer.", recipe.steps)
    }

    @Test
    fun leeMicrodatos() {
        val recipe = html(
            """<div itemtype="http://schema.org/Recipe"><h2 itemprop="name">Flan</h2><li itemprop="ingredients">4 huevos</li>
            <div itemprop="recipeInstructions"><p>Batir.</p><p>Hornear.</p></div></div>""",
        )!!
        assertEquals("Flan", recipe.title)
        assertEquals("4 huevos", recipe.ingredients)
        assertEquals("Batir.\nHornear.", recipe.steps)
    }

    @Test
    fun leeTitulosYListas() {
        val recipe = html(
            """<h1>Lentejas</h1><p>Intro.</p><p><strong>Ingredientes 4 personas</strong>:</p><ul><li><p>Lentejas, 550 g.</p></li>
            <li><div>1</div><div>cebolla</div></li></ul><p>Más texto.</p><h3>Forma de elaboración</h3><ol><li>1. Remojar.</li>
            <li>2. Cocer.</li></ol><footer><ul><li>Aviso legal</li><li>Contacto</li></ul></footer>""",
        )!!
        assertEquals("Lentejas", recipe.title)
        assertEquals("4 personas", recipe.servings)
        assertEquals("Lentejas, 550 g.\n1 cebolla", recipe.ingredients)
        assertEquals("Remojar.\nCocer.", recipe.steps)
    }

    @Test
    fun completaDatosEstructuradosPobresConLaPagina() {
        val recipe = html(
            """<script type="application/ld+json">{"@type":"Recipe","name":"Tarta","recipeYield":"4",
            "recipeIngredient":["Galletas","mantequilla"],
            "recipeInstructions":[{"@type":"HowToStep","text":"Esta receta no tiene aun los pasos."}]}</script>
            <h2>Ingredientes&nbsp;</h2><ul><li>1 paquete de galletas</li><li>100 gramos de mantequilla</li></ul>
            <h2>Cómo hacer la tarta</h2><p>1.- Trituramos las galletas hasta hacerlas polvo.</p><figure></figure>
            <p>2.- Mezclamos con la mantequilla y enfriamos.</p><div><p>Autor</p></div>""",
        )!!
        assertEquals("Tarta", recipe.title)
        assertEquals("4 raciones", recipe.servings)
        assertEquals("1 paquete de galletas\n100 gramos de mantequilla", recipe.ingredients)
        assertEquals("Trituramos las galletas hasta hacerlas polvo.\nMezclamos con la mantequilla y enfriamos.", recipe.steps)
    }

    @Test
    fun paginaSinReceta() = assertNull(html("<h1>Noticias</h1><p>Nada que cocinar.</p>"))

    @Test
    fun leeTextoDeInstagram() {
        val recipe = parseText(
            """
            🍪 Galletas de avena 🍪

            🛒 INGREDIENTES (4 personas):
            ▪️ 200 g de avena
            • 2 plátanos
            - Canela al gusto

            👩‍🍳 Preparación:
            1️⃣ Machaca los plátanos.
            2. Mezcla todo.
            180 ºC durante 15 minutos.

            #recetas #galletas
            """.trimIndent(),
        )!!
        assertEquals("Galletas de avena 🍪", recipe.title)
        assertEquals("4 personas", recipe.servings)
        assertEquals("200 g de avena\n2 plátanos\nCanela al gusto", recipe.ingredients)
        assertEquals("Machaca los plátanos.\nMezcla todo.\n180 ºC durante 15 minutos.", recipe.steps)
    }

    @Test
    fun leeTextoSinTituloDeIngredientes() {
        val recipe = parseText("Bizcocho\n3 huevos\n200 g de harina\nPreparación\nMezclar y hornear.")!!
        assertEquals("3 huevos\n200 g de harina", recipe.ingredients)
        assertEquals("Mezclar y hornear.", recipe.steps)
    }

    @Test
    fun leeIngredientesEnUnaLinea() {
        val recipe = parseText("Pan\nIngredientes: 500 g de harina, 300 ml de agua\nElaboración: amasar.")!!
        assertEquals("500 g de harina\n300 ml de agua", recipe.ingredients)
        assertEquals("amasar.", recipe.steps)
    }
}
