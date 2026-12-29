package com.mirecetario

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat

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

    /** Recibe el enlace, el texto o las capturas de "Compartir → MiRecetario". */
    private fun handleShare(intent: Intent) {
        if (intent.type?.startsWith("image/") == true) {
            val images = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            } else {
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            }
            if (images.isNotEmpty()) viewModel.importScreenshots(images)
        } else if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let(viewModel::import)
        }
    }
}

/** Iconos de la barra de estado oscuros o claros, según el color que tengan detrás. */
@Composable
private fun StatusBarIcons(dark: Boolean) {
    val activity = LocalActivity.current ?: return
    SideEffect {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars = dark
    }
}

@Composable
private fun App(vm: RecipeViewModel) {
    val recipes by vm.recipes.collectAsState()
    val folders = recipes.orEmpty().map { it.folder }.filter { it.isNotEmpty() }.distinct().sorted()

    when (val screen = vm.screen) {
        Screen.List -> {
            // Una carpeta deja de existir al quedarse sin recetas: entonces se vuelve al inicio.
            val open = vm.shelf
            val shelf = open?.takeIf { shelf -> recipes.orEmpty().any { it in shelf } }
            LaunchedEffect(shelf) { if (vm.shelf == open) vm.shelf = shelf }
            key(shelf) {
                ListScreen(
                    recipes,
                    folders,
                    shelf,
                    onShelf = { vm.shelf = it },
                    vm.updateState,
                    onMove = vm::move,
                    onRename = vm::renameFolder,
                    onOpen = { vm.screen = Screen.Detail(it) },
                    onAdd = { vm.importState = ImportState() },
                    onUpdate = vm::installUpdate,
                )
            }
        }
        is Screen.Detail -> recipes?.find { it.id == screen.id }?.let { recipe ->
            DetailScreen(
                recipe,
                folders,
                onFolder = { vm.save(recipe.copy(folder = it)) },
                onBack = { vm.screen = Screen.List },
                onEdit = { vm.screen = Screen.Edit(recipe) },
                onDelete = { vm.delete(recipe) },
            )
        }
        is Screen.Edit -> EditScreen(
            screen.draft,
            folders,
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
            onImages = vm::importScreenshots,
            onDismiss = { vm.importState = null },
        )
    }
}

@Composable
private fun ListScreen(
    recipes: List<Recipe>?,
    folders: List<String>,
    shelf: Shelf?,
    onShelf: (Shelf?) -> Unit,
    updateState: UpdateState?,
    onMove: (List<Long>, String) -> Unit,
    onRename: (String, String) -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onUpdate: () -> Unit,
) {
    // Sin carpetas creadas, el inicio enseña directamente las recetas.
    val showFolders = shelf == null && folders.isNotEmpty()
    val visible = if (showFolders) emptyList() else recipes.orEmpty().filter { shelf == null || it in shelf }
    val listState = rememberLazyListState()
    val headerVisible by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    StatusBarIcons(dark = !headerVisible && !isSystemInDarkTheme())

    /** Recetas marcadas para mover, o null si no se está seleccionando. */
    var selection by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    var pickFolder by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    fun toggle(id: Long) {
        val ids = selection.orEmpty()
        selection = if (id in ids) ids - id else ids + id
    }
    BackHandler(enabled = shelf != null || selection != null) {
        if (selection != null) selection = null else onShelf(null)
    }

    Scaffold(
        bottomBar = {
            selection?.let { SelectionBar(it.size, onCancel = { selection = null }, onMove = { pickFolder = true }) }
        },
        floatingActionButton = {
            if (selection == null) ExtendedFloatingActionButton(
                text = { Text("Añadir receta") },
                icon = { Icon(painterResource(R.drawable.ic_add), "Añadir receta") },
                onClick = onAdd,
                containerColor = Yolk,
                contentColor = Aubergine,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 96.dp),
        ) {
            item {
                ListHeader(
                    shelf?.title ?: "Mi\nRecetario",
                    if (showFolders) recipes.orEmpty().size else visible.size,
                    onBack = { onShelf(null) }.takeIf { shelf != null },
                    onRename = { renaming = true }.takeIf { !shelf?.name.isNullOrEmpty() && selection == null },
                    onSelect = { selection = emptyList() }.takeIf { visible.isNotEmpty() && selection == null },
                )
            }
            if (updateState != null) item { UpdateCard(updateState, onUpdate) }
            if (recipes?.isEmpty() == true) item { EmptyList() }
            if (showFolders) {
                val shelves = folders.map { Shelf(it) } +
                    listOfNotNull(Shelf("").takeIf { none -> recipes.orEmpty().any { it in none } }, Shelf(null))
                itemsIndexed(shelves.chunked(2)) { row, pair ->
                    Row(
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEachIndexed { column, it ->
                            FolderTile(
                                it,
                                recipes.orEmpty().count { recipe -> recipe in it },
                                if (it.name.isNullOrEmpty()) null else swatchOf(row * 2 + column),
                                Modifier.weight(1f).fillMaxHeight(),
                            ) { onShelf(it) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            items(visible, key = { it.id }) {
                RecipeCard(
                    it,
                    selected = selection?.contains(it.id),
                    onClick = { if (selection == null) onOpen(it.id) else toggle(it.id) },
                    onLongClick = { toggle(it.id) },
                )
            }
        }
        if (!headerVisible) {
            Spacer(
                Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.background),
            )
        }
    }

    if (renaming) {
        val name = shelf?.name.orEmpty()
        RenameDialog(name, folders, onRename = { renaming = false; onRename(name, it) }, onDismiss = { renaming = false })
    }
    if (pickFolder) {
        val ids = selection.orEmpty()
        FolderDialog(
            // Solo se marca la carpeta actual si es la misma para todas.
            recipes.orEmpty().filter { it.id in ids }.map { it.folder }.distinct().singleOrNull(),
            folders,
            onPick = { pickFolder = false; selection = null; onMove(ids, it) },
            onDismiss = { pickFolder = false },
        )
    }
}

@Composable
private fun SelectionBar(count: Int, onCancel: () -> Unit, onMove: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onCancel) { Text("Cancelar") }
            Text(
                when (count) {
                    0 -> "Toca las recetas"
                    1 -> "1 seleccionada"
                    else -> "$count seleccionadas"
                },
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            Button(onMove, enabled = count > 0) { Text("Mover") }
        }
    }
}

@Composable
private fun ListHeader(
    title: String,
    count: Int,
    onBack: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onSelect: (() -> Unit)?,
) {
    Box(Modifier.fillMaxWidth().clipToBounds().background(Tomato)) {
        // El huevo del logo, grande y cortado por el borde. En las carpetas baja para no tapar «Seleccionar».
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            Modifier.matchParentSize().wrapContentSize(Alignment.BottomEnd, unbounded = true)
                .offset(x = 115.dp, y = if (onBack == null) 70.dp else 110.dp).size(320.dp).rotate(14f),
        )
        Column(Modifier.statusBarsPadding().padding(start = 20.dp, top = 72.dp, bottom = 28.dp)) {
            Text(
                title,
                Modifier.padding(end = if (onBack == null) 20.dp else 116.dp),
                color = EggWhite,
                style = MaterialTheme.typography.run { if (title.split(" ", "\n").any { it.length > 10 }) headlineMedium else displayMedium },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when (count) {
                    0 -> "Tu cocina, en un sitio"
                    1 -> "1 receta guardada"
                    else -> "$count recetas guardadas"
                },
                Modifier.padding(top = 8.dp),
                color = EggWhite,
            )
        }
        if (onBack != null) {
            IconButton(onBack, Modifier.statusBarsPadding().padding(8.dp)) {
                Icon(painterResource(R.drawable.ic_back), "Volver a las carpetas", tint = EggWhite)
            }
        }
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            if (onRename != null) {
                IconButton(onRename) { Icon(painterResource(R.drawable.ic_edit), "Cambiar nombre", tint = EggWhite) }
            }
            if (onSelect != null) {
                TextButton(onSelect, colors = ButtonDefaults.textButtonColors(contentColor = EggWhite)) { Text("Seleccionar") }
            }
        }
    }
}

/** Silueta de carpeta: el cuerpo con una pestaña arriba a la izquierda. */
@Composable
private fun folderShape(): Shape = with(LocalDensity.current) {
    val tab = 14.dp.toPx()
    val corner = CornerRadius(16.dp.toPx())
    val tabCorner = CornerRadius(10.dp.toPx())
    remember(tab) {
        GenericShape { size: Size, _ ->
            addRoundRect(RoundRect(0f, 0f, size.width * 0.45f, tab * 3, tabCorner, tabCorner))
            addRoundRect(RoundRect(0f, tab, size.width, size.height, CornerRadius.Zero, corner, corner, corner))
        }
    }
}

/** [swatch] es null en los apartados que no son carpetas del usuario. */
@Composable
private fun FolderTile(shelf: Shelf, count: Int, swatch: Swatch?, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick,
        modifier.heightIn(min = 136.dp),
        shape = folderShape(),
        color = swatch?.background ?: MaterialTheme.colorScheme.outlineVariant,
        contentColor = swatch?.content ?: MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 30.dp, bottom = 14.dp)) {
            Text(
                shelf.title,
                style = MaterialTheme.typography.titleLarge.run { if (shelf.title.split(" ").any { it.length > 10 }) copy(fontSize = 18.sp) else this },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Text(count(count, "receta"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun FolderChip(name: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected, onClick, { Text(name) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

private val SUGGESTED_FOLDERS = listOf("Comidas", "Cenas", "Desayunos", "Postres")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderDialog(current: String?, folders: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var newFolder by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Carpeta") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolderChip("Sin carpeta", current == "") { onPick("") }
                    (folders + SUGGESTED_FOLDERS).distinct().forEach { FolderChip(it, it == current) { onPick(it) } }
                }
                OutlinedTextField(
                    newFolder, { newFolder = it }, Modifier.fillMaxWidth(),
                    label = { Text("Nueva carpeta") }, singleLine = true,
                )
            }
        },
        confirmButton = { TextButton({ onPick(newFolder.trim()) }, enabled = newFolder.isNotBlank()) { Text("Crear") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun RenameDialog(current: String, folders: List<String>, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var input by rememberSaveable { mutableStateOf(current) }
    val name = input.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambiar nombre") },
        text = {
            OutlinedTextField(
                input, { input = it }, Modifier.fillMaxWidth(),
                label = { Text("Nombre de la carpeta") },
                supportingText = if (name != current && name in folders) {
                    { Text("Ya existe: se juntarán las recetas de las dos.") }
                } else null,
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton({ onRename(name) }, enabled = name.isNotEmpty() && name != current) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun EmptyList() {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Guarda la primera", style = MaterialTheme.typography.headlineSmall)
        Text("En el navegador, abre una receta y pulsa Compartir → MiRecetario. No hace falta copiar nada.")
        Text("También puedes pulsar «Añadir receta» y pegar un enlace o el texto de una publicación.")
    }
}

private fun count(number: Int, noun: String) = if (number == 1) "1 $noun" else "$number ${noun}s"

/** [selected] es null cuando no se está seleccionando. */
@Composable
private fun RecipeCard(recipe: Recipe, selected: Boolean?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val swatch = swatchOf(recipe)
    val ingredients = recipe.ingredients.lines().count { it.isNotBlank() }
    val steps = recipe.steps.lines().count { it.isNotBlank() }
    // Ficha de papel con una franja de color; el color macizo se reserva para las carpetas.
    val shape = RoundedCornerShape(12.dp)
    Surface(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).clip(shape)
            .combinedClickable(onLongClickLabel = "Seleccionar", onLongClick = onLongClick, onClick = onClick)
            .semantics { if (selected != null) this.selected = selected },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.width(10.dp).fillMaxHeight(), shape = RectangleShape, color = swatch.background) {}
            Column(Modifier.weight(1f).padding(16.dp)) {
                Text(
                    recipe.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(recipe.folder.takeIf { it.isNotEmpty() }, count(ingredients, "ingrediente"), count(steps, "paso").takeIf { steps > 0 }).joinToString(" · "),
                    Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (selected != null) {
                Icon(
                    painterResource(if (selected) R.drawable.ic_checked else R.drawable.ic_unchecked),
                    contentDescription = null,
                    Modifier.padding(end = 16.dp).size(28.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun UpdateCard(state: UpdateState, onUpdate: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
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
private fun DetailScreen(
    recipe: Recipe,
    folders: List<String>,
    onFolder: (String) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var pickFolder by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showCard by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val swatch = swatchOf(recipe)
    if (showCard) {
        CardScreen(recipe, onBack = { showCard = false })
        return
    }
    BackHandler(onBack = onBack)
    StatusBarIcons(dark = swatch.content == Aubergine)

    Surface(Modifier.fillMaxSize()) {
        Column {
            Surface(color = swatch.background, contentColor = swatch.content) {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(4.dp)) {
                        ActionIcon(R.drawable.ic_back, "Volver", onBack)
                        Spacer(Modifier.weight(1f))
                        ActionIcon(R.drawable.ic_card, "Ver en una tarjeta") { showCard = true }
                        if (recipe.url.isNotEmpty()) {
                            ActionIcon(R.drawable.ic_web, "Ver la web original") { uriHandler.openUri(recipe.url) }
                        }
                        ActionIcon(R.drawable.ic_edit, "Editar", onEdit)
                        ActionIcon(R.drawable.ic_delete, "Eliminar") { confirmDelete = true }
                    }
                    Text(
                        recipe.title,
                        Modifier.clickable(onClickLabel = "Editar", onClick = onEdit).padding(horizontal = 20.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (recipe.servings.isNotEmpty()) {
                        Text(recipe.servings, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp))
                    }
                    TextButton(
                        { pickFolder = true },
                        Modifier.padding(horizontal = 8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = swatch.content),
                    ) {
                        Icon(painterResource(R.drawable.ic_folder), null, Modifier.padding(end = 8.dp))
                        Text(recipe.folder.ifEmpty { "Añadir a una carpeta" })
                    }
                    PrimaryTabRow(
                        selectedTabIndex = tab,
                        containerColor = swatch.background,
                        contentColor = swatch.content,
                        indicator = {
                            TabRowDefaults.PrimaryIndicator(
                                Modifier.tabIndicatorOffset(tab, matchContentSize = true),
                                width = Dp.Unspecified,
                                height = 4.dp,
                                color = swatch.content,
                            )
                        },
                        divider = {},
                    ) {
                        listOf("Receta", "Ingredientes").forEachIndexed { index, name ->
                            Tab(tab == index, { tab = index }, text = { Text(name) }, unselectedContentColor = swatch.content)
                        }
                    }
                }
            }
            if (tab == 0) StepList(recipe) else IngredientList(recipe)
        }
    }

    if (pickFolder) {
        FolderDialog(recipe.folder, folders, onPick = { pickFolder = false; onFolder(it) }, onDismiss = { pickFolder = false })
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
private fun ActionIcon(icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick) { Icon(painterResource(icon), description) }
}

@Composable
private fun listPadding() = PaddingValues(
    start = 20.dp,
    end = 20.dp,
    top = 20.dp,
    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
)

@Composable
private fun StepList(recipe: Recipe) {
    val steps = recipe.steps.lines().filter { it.isNotBlank() }
    LazyColumn(contentPadding = listPadding(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (steps.isEmpty()) item { Text("Esta receta no tiene pasos guardados. Puedes añadirlos con el lápiz de arriba.") }
        itemsIndexed(steps) { index, step ->
            Row {
                Text(
                    "${index + 1}",
                    Modifier.widthIn(min = 48.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(step, Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun IngredientList(recipe: Recipe) {
    LazyColumn(contentPadding = listPadding()) {
        items(recipe.ingredients.lines().filter { it.isNotBlank() }.map(::parseIngredient)) { ingredient ->
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(ingredient.name.replaceFirstChar { it.uppercase() }, Modifier.weight(5f))
                Text(
                    ingredient.quantity,
                    Modifier.weight(4f),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    textAlign = TextAlign.End,
                )
            }
            HorizontalDivider()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditScreen(
    draft: Recipe,
    folders: List<String>,
    onChange: (Recipe) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    var pickFolder by remember { mutableStateOf(false) }
    BackHandler(onBack = onCancel)
    StatusBarIcons(dark = !isSystemInDarkTheme())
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
            OutlinedButton({ pickFolder = true }) {
                Icon(painterResource(R.drawable.ic_folder), null, Modifier.padding(end = 8.dp))
                Text(draft.folder.ifEmpty { "Añadir a una carpeta" })
            }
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
    if (pickFolder) {
        FolderDialog(
            draft.folder, folders,
            onPick = { pickFolder = false; onChange(draft.copy(folder = it)) },
            onDismiss = { pickFolder = false },
        )
    }
}

@Composable
private fun ImportDialog(
    state: ImportState,
    onInput: (String) -> Unit,
    onImport: () -> Unit,
    onImages: (List<Uri>) -> Unit,
    onDismiss: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {
        if (it.isNotEmpty()) onImages(it)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir receta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(state.message.ifEmpty { "Consejo: desde el navegador puedes usar Compartir → MiRecetario sin copiar el enlace." })
                OutlinedTextField(
                    state.input, onInput, Modifier.fillMaxWidth(),
                    enabled = !state.loading,
                    label = { Text(if (state.url.isEmpty()) "Enlace o texto de la receta" else "Texto de la receta") },
                    maxLines = 8,
                )
                if (state.loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text("Leer de capturas")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onImport, enabled = state.input.isNotBlank() && !state.loading) { Text("Importar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
