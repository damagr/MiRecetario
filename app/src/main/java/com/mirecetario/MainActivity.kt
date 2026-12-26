package com.mirecetario

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val viewModel: RecipeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            AppTheme { App(viewModel) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** Recibe el enlace o el texto de "Compartir → MiRecetario". */
    private fun handleShare(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let(viewModel::import)
        }
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun App(vm: RecipeViewModel) {
    val recipes by vm.recipes.collectAsState()

    when (val screen = vm.screen) {
        Screen.List -> ListScreen(
            recipes,
            vm.updateState,
            onOpen = { vm.screen = Screen.Detail(it) },
            onAdd = { vm.importState = ImportState() },
            onUpdate = vm::installUpdate,
        )
        is Screen.Detail -> recipes?.find { it.id == screen.id }?.let { recipe ->
            DetailScreen(
                recipe,
                onBack = { vm.screen = Screen.List },
                onEdit = { vm.screen = Screen.Edit(recipe) },
                onDelete = { vm.delete(recipe) },
            )
        }
        is Screen.Edit -> EditScreen(
            screen.draft,
            onChange = { vm.screen = Screen.Edit(it) },
            onCancel = { vm.screen = if (screen.draft.id == 0L) Screen.List else Screen.Detail(screen.draft.id) },
            onSave = { vm.save(screen.draft) },
        )
    }

    vm.importState?.let { state ->
        ImportDialog(
            state,
            onInput = { vm.importState = state.copy(input = it) },
            onImport = { vm.import(state.input) },
            onDismiss = { vm.importState = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListScreen(
    recipes: List<Recipe>?,
    updateState: UpdateState?,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onUpdate: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("MiRecetario") }) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = onAdd) { Text("Añadir receta") } },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 88.dp)) {
            if (updateState != null) item { UpdateCard(updateState, onUpdate) }
            if (recipes?.isEmpty() == true) item {
                Text(
                    "Aún no tienes recetas. Pulsa «Añadir receta» y pega un enlace, o usa Compartir → MiRecetario desde el navegador.",
                    Modifier.padding(24.dp),
                )
            }
            items(recipes.orEmpty(), key = { it.id }) { recipe ->
                ListItem(
                    supportingContent = { Text("${recipe.ingredients.lines().count { it.isNotBlank() }} ingredientes") },
                    modifier = Modifier.clickable { onOpen(recipe.id) },
                ) { Text(recipe.title) }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun UpdateCard(state: UpdateState, onUpdate: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.failed) "No se ha podido descargar la actualización." else "Versión ${state.update.version} disponible",
                Modifier.weight(1f).padding(vertical = 16.dp),
            )
            TextButton(onUpdate, enabled = !state.downloading) {
                Text(if (state.downloading) "Descargando…" else if (state.failed) "Reintentar" else "Actualizar")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailScreen(recipe: Recipe, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { TextButton(onBack) { Text("Volver") } },
                actions = {
                    if (recipe.url.isNotEmpty()) TextButton({ uriHandler.openUri(recipe.url) }) { Text("Ver web") }
                    TextButton(onEdit) { Text("Editar") }
                    TextButton({ confirmDelete = true }) { Text("Eliminar") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                recipe.title,
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (recipe.servings.isNotEmpty()) Text(recipe.servings, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Receta") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Ingredientes") })
            }
            if (tab == 0) StepList(recipe) else IngredientList(recipe)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar esta receta?") },
            text = { Text(recipe.title) },
            confirmButton = { TextButton(onDelete) { Text("Eliminar") } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun StepList(recipe: Recipe) {
    val steps = recipe.steps.lines().filter { it.isNotBlank() }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (steps.isEmpty()) item { Text("Esta receta no tiene pasos guardados.") }
        itemsIndexed(steps) { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${index + 1}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(step)
            }
        }
    }
}

@Composable
private fun IngredientList(recipe: Recipe) {
    LazyColumn {
        items(recipe.ingredients.lines().filter { it.isNotBlank() }.map(::parseIngredient)) { ingredient ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(ingredient.name, Modifier.weight(2f))
                Text(ingredient.quantity, Modifier.weight(1f), fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditScreen(draft: Recipe, onChange: (Recipe) -> Unit, onCancel: () -> Unit, onSave: () -> Unit) {
    BackHandler(onBack = onCancel)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (draft.id == 0L) "Revisar receta" else "Editar receta") },
                navigationIcon = { TextButton(onCancel) { Text("Cancelar") } },
                actions = {
                    TextButton(onSave, enabled = draft.title.isNotBlank() && draft.ingredients.isNotBlank()) { Text("Guardar") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val width = Modifier.fillMaxWidth()
            OutlinedTextField(draft.title, { onChange(draft.copy(title = it)) }, width, label = { Text("Título") })
            OutlinedTextField(draft.servings, { onChange(draft.copy(servings = it)) }, width, label = { Text("Raciones") })
            OutlinedTextField(
                draft.ingredients, { onChange(draft.copy(ingredients = it)) }, width,
                label = { Text("Ingredientes (uno por línea)") },
            )
            OutlinedTextField(
                draft.steps, { onChange(draft.copy(steps = it)) }, width,
                label = { Text("Pasos (uno por línea)") },
            )
        }
    }
}

@Composable
private fun ImportDialog(state: ImportState, onInput: (String) -> Unit, onImport: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir receta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.message.isNotEmpty()) Text(state.message)
                OutlinedTextField(
                    state.input, onInput, Modifier.fillMaxWidth(),
                    enabled = !state.loading,
                    label = { Text(if (state.url.isEmpty()) "Enlace o texto de la receta" else "Texto de la receta") },
                    maxLines = 8,
                )
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onImport, enabled = state.input.isNotBlank() && !state.loading) { Text("Importar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
