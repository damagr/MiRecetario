package com.mirecetario

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.jsoup.Jsoup
import java.io.IOException

sealed interface Screen {
    data object List : Screen
    data class Detail(val id: Long) : Screen
    data class Edit(val draft: Recipe) : Screen
}

/** Lo que se abre desde el inicio: una carpeta, las recetas sin carpeta ("") o todas (null). */
data class Shelf(val name: String?) {
    val title get() = name?.ifEmpty { "Sin carpeta" } ?: "Todas"

    operator fun contains(recipe: Recipe) = name == null || recipe.folder == name
}

/** Estado del diálogo de importación. [url] es el enlace del que falta pegar el texto. */
data class ImportState(
    val input: String = "",
    val url: String = "",
    val message: String = "",
    val loading: Boolean = false,
)

data class UpdateState(val update: Update, val downloading: Boolean = false, val failed: Boolean = false)

private val URL = Regex("""https?://\S+""")
private const val USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36"

class RecipeViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = Room.databaseBuilder(app, RecipeDatabase::class.java, "recetas.db")
        .addMigrations(ADD_FOLDER).build().recipes()

    /** null mientras se cargan. */
    val recipes = dao.all().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var screen by mutableStateOf<Screen>(Screen.List)
    var importState by mutableStateOf<ImportState?>(null)

    /** Carpeta abierta, o null en el inicio. */
    var shelf by mutableStateOf<Shelf?>(null)

    /** null si la app está al día. */
    var updateState by mutableStateOf<UpdateState?>(null)
        private set

    init {
        viewModelScope.launch {
            val update = withContext(Dispatchers.IO) {
                try {
                    findUpdate()
                } catch (_: IOException) { // sin conexión: se comprobará la próxima vez
                    null
                } catch (_: JSONException) {
                    null
                }
            }
            updateState = update?.let { UpdateState(it) }
        }
    }

    fun installUpdate() {
        val update = updateState?.update ?: return
        updateState = UpdateState(update, downloading = true)
        viewModelScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) { downloadApk(getApplication(), update) }
                updateState = UpdateState(update)
                installApk(getApplication(), apk)
            } catch (_: IOException) {
                updateState = UpdateState(update, failed = true)
            }
        }
    }

    fun import(input: String) {
        val url = URL.find(input)?.value ?: importState?.url.orEmpty()
        val text = input.replace(URL, "")
        importState = ImportState(input, url)

        val fromText = parseText(text)
        when {
            fromText != null -> edit(fromText.copy(url = url))
            url.isEmpty() || text.length > 300 ->
                importState = ImportState(input, url, "No he encontrado los ingredientes en el texto.")
            "instagram.com" in url -> askForText(
                url,
                "Instagram no permite leer publicaciones sin iniciar sesión. Elige capturas donde se lea la receta, o pega aquí su texto.",
            )
            else -> download(url)
        }
    }

    private fun download(url: String) {
        val loading = ImportState(url, url, loading = true)
        importState = loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    // Android bloquea el tráfico http sin cifrar.
                    val doc = Jsoup.connect(url.replace("http://", "https://"))
                        .userAgent(USER_AGENT).timeout(20_000).maxBodySize(0).get()
                    // Dirección final: los enlaces acortados (share.google) redirigen a la receta.
                    Result.success(parseHtml(doc, doc.location()))
                } catch (e: IOException) {
                    Result.failure(e)
                } catch (e: IllegalArgumentException) { // enlace mal escrito
                    Result.failure(e)
                }
            }
            if (importState != loading) return@launch // cancelado por el usuario
            val recipe = result.getOrNull()
            when {
                recipe != null -> edit(recipe)
                result.isFailure -> askForText(
                    url, "No he podido abrir la página. Revisa la conexión o copia el texto de la receta y pégalo aquí.",
                )
                else -> askForText(
                    url, "No he encontrado la receta en la página. Copia el texto de la receta y pégalo aquí.",
                )
            }
        }
    }

    fun importScreenshots(images: List<Uri>) {
        val url = importState?.url.orEmpty()
        val loading = ImportState(url = url, message = "Leyendo las capturas…", loading = true)
        importState = loading
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    readScreenshots(getApplication(), images)
                } catch (_: IOException) {
                    ""
                }
            }
            if (importState != loading) return@launch // cancelado por el usuario
            val recipe = parseText(text)
            if (recipe != null) {
                edit(recipe.copy(url = url))
            } else {
                importState = ImportState(
                    text, url,
                    if (text.isEmpty()) "No he podido leer texto en las capturas."
                    else "No distingo los ingredientes. Pon «Ingredientes» y «Preparación» en la línea anterior a cada parte.",
                )
            }
        }
    }

    private fun askForText(url: String, message: String) {
        importState = ImportState(url = url, message = message)
    }

    private fun edit(recipe: Recipe) {
        importState = null
        screen = Screen.Edit(recipe)
    }

    fun save(recipe: Recipe) {
        viewModelScope.launch { dao.save(recipe) }
        if (recipe.id == 0L) shelf = null // la receta nueva puede ser de otra carpeta
        screen = if (recipe.id == 0L) Screen.List else Screen.Detail(recipe.id)
    }

    fun move(ids: List<Long>, folder: String) {
        viewModelScope.launch { dao.move(ids, folder) }
    }

    fun renameFolder(from: String, to: String) {
        viewModelScope.launch {
            dao.renameFolder(from, to)
            // La carpeta abierta debe existir ya en la lista; si no, se volvería al inicio.
            recipes.first { list -> list.orEmpty().none { it.folder == from } }
            shelf = Shelf(to)
        }
    }

    fun delete(recipe: Recipe) {
        screen = Screen.List
        viewModelScope.launch { dao.delete(recipe) }
    }
}
