package com.mirecetario

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotsTest {
    /** Simula una captura con letra de 10 px de ancho y 300 px de pantalla. */
    private fun line(text: String) = OcrLine(text, 0, text.length * 10)

    @Test
    fun uneLineasPartidasYQuitaRuido() {
        val text = joinWrappedLines(
            listOf(
                "16:35", "Ingredientes:", "200 g de chocolate negro para", "fundir", "2 huevos", "sal", "Preparación:",
                "Funde el chocolate al baño", "maría y mezcla.", "Ver traducción", "2 huevos", "Hornea.",
            ).map(::line),
        )
        assertEquals(
            "Ingredientes:\n200 g de chocolate negro para fundir\n2 huevos\nsal\nPreparación:\n" +
                "Funde el chocolate al baño maría y mezcla.\nHornea.",
            text,
        )
    }
}
