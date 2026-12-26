package com.mirecetario

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.IOException
import java.util.concurrent.ExecutionException

/** Línea leída de una captura, con sus bordes izquierdo y derecho en píxeles. */
data class OcrLine(val text: String, val left: Int, val right: Int)

/** Lee el texto de las capturas en el propio móvil, sin conexión. */
fun readScreenshots(context: Context, images: List<Uri>): String {
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        val lines = images.flatMap { uri ->
            Tasks.await(recognizer.process(InputImage.fromFilePath(context, uri))).textBlocks
                .flatMap { it.lines }
                .sortedBy { it.boundingBox?.top ?: 0 }
                .map { OcrLine(it.text, it.boundingBox?.left ?: 0, it.boundingBox?.right ?: 0) }
        }
        return joinWrappedLines(lines)
    } catch (e: ExecutionException) {
        throw IOException(e)
    } catch (e: SecurityException) { // la otra app no ha dado permiso para leer la imagen
        throw IOException(e)
    } finally {
        recognizer.close()
    }
}

// Hora de la barra de estado y botones de Instagram.
private val NOISE = Regex(
    """^(?:\d{1,2}:\d{2}\b.*|ver traducci[oó]n|see translation|seguir|follow|responder|reply|me gusta|""" +
        """a[ñn]ade un comentario.*|add a comment.*|(?:\.\.\.|…)?\s*(?:m[aá]s|menos|more|less))$""",
    RegexOption.IGNORE_CASE,
)
private val STARTS_NEW_LINE = Regex("""^(?:[^\p{L}\p{N}¿¡("]|[\d½¼¾⅓⅔⅛])""")

/**
 * Une las líneas que la pantalla partió por falta de ancho: aquellas en las que
 * la primera palabra de la siguiente ya no cabía.
 */
fun joinWrappedLines(lines: List<OcrLine>): String {
    // Al hacer scroll entre capturas se repiten líneas.
    val useful = lines.filterNot { NOISE.matches(it.text.trim()) }.distinctBy { it.text }
    val rightEdge = useful.maxOfOrNull { it.right } ?: return ""
    val result = StringBuilder()
    useful.forEachIndexed { index, line ->
        if (index > 0) {
            val previous = useful[index - 1]
            val charWidth = (previous.right - previous.left) / previous.text.length.coerceAtLeast(1)
            val nextWord = (line.text.substringBefore(' ').length + 1) * charWidth
            val wrapped = previous.right + nextWord > rightEdge && !STARTS_NEW_LINE.containsMatchIn(line.text)
            result.append(if (wrapped) ' ' else '\n')
        }
        result.append(line.text)
    }
    return result.toString()
}
