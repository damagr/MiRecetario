package com.mirecetario

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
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
    private val dao = Room.databaseBuilder(app, RecipeDatabase::class.java, "recetas.db").build().recipes()

    /** null mientras se cargan. */
    val recipes = dao.all().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var screen by mutableStateOf<Screen>(Screen.List)
    var importState by mutableStateOf<ImportState?>(null)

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
                "Instagram no permite leer publicaciones sin iniciar sesión. Copia el texto de la publicación y pégalo aquí.",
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
                    Result.success(parseHtml(doc, url))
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

    private fun askForText(url: String, message: String) {
        importState = ImportState(url = url, message = message)
    }

    private fun edit(recipe: Recipe) {
        importState = null
        screen = Screen.Edit(recipe)
    }

    fun save(recipe: Recipe) {
        viewModelScope.launch { dao.save(recipe) }
        screen = if (recipe.id == 0L) Screen.List else Screen.Detail(recipe.id)
    }

    fun delete(recipe: Recipe) {
        screen = Screen.List
        viewModelScope.launch { dao.delete(recipe) }
    }
}
