package app.keeporsweep.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.keeporsweep.BuildConfig
import app.keeporsweep.R
import app.keeporsweep.data.Album
import app.keeporsweep.data.ImmichApi
import app.keeporsweep.data.MediaFilter
import app.keeporsweep.data.MonthBucket
import app.keeporsweep.data.Session
import app.keeporsweep.data.SessionMode
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private enum class Tab(val label: String, val icon: ImageVector) {
    SWIPE("Sweep", Icons.Rounded.Swipe),
    TRASH("Trash", Icons.Rounded.DeleteOutline),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

@Composable
fun AppRoot(vm: MainViewModel) {
    if (vm.api == null) {
        LoginScreen(vm)
        return
    }
    var tab by rememberSaveable { mutableStateOf(Tab.SWIPE) }
    val snackbar = remember { SnackbarHostState() }
    BackHandler(tab != Tab.SWIPE) { tab = Tab.SWIPE }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = {
                            if (t == Tab.TRASH && vm.trash.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text(vm.trash.size.toString()) } }) { Icon(t.icon, null) }
                            } else Icon(t.icon, null)
                        },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            when (tab) {
                Tab.SWIPE -> if (vm.session == null) SetupScreen(vm) else SwipeScreen(vm) { tab = Tab.TRASH }
                Tab.TRASH -> TrashScreen(vm, snackbar)
                Tab.SETTINGS -> SettingsScreen(vm, snackbar)
            }
        }
    }
}

// ---------------------------------------------------------------- Login

@Composable
private fun LoginScreen(vm: MainViewModel) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            Image(
                painterResource(R.drawable.ic_launcher_foreground), null,
                Modifier.size(120.dp).clip(RoundedCornerShape(32.dp)).background(ImmichPrimary),
            )
            Spacer(Modifier.height(20.dp))
            Text("Keep or Sweep", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                "Swipe through your Immich library and clear out what you don't need.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 32.dp),
            )
            ConnectionForm(vm, buttonLabel = "Login", onSuccess = {})
        }
    }
}

@Composable
private fun ConnectionForm(vm: MainViewModel, buttonLabel: String, onSuccess: (String) -> Unit) {
    var url by rememberSaveable { mutableStateOf(vm.serverUrl) }
    var key by rememberSaveable { mutableStateOf(vm.apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = url, onValueChange = { url = it; error = null },
            label = { Text("Server Endpoint URL") },
            placeholder = { Text("https://photos.example.com") },
            leadingIcon = { Icon(Icons.Rounded.Dns, null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = key, onValueChange = { key = it; error = null },
            label = { Text("API Key") },
            leadingIcon = { Icon(Icons.Rounded.Key, null) },
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (showKey) "Hide" else "Show")
                }
            },
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Create one in Immich under Account Settings → API Keys. It needs permission to read assets, albums and timeline, and to delete assets (or just \"all\").",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp, start = 4.dp))
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                busy = true; error = null
                scope.launch {
                    val err = vm.connect(url, key)
                    busy = false
                    if (err == null) onSuccess("Connected as ${vm.userName}") else error = err
                }
            },
            enabled = !busy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text(buttonLabel)
        }
    }
}

// ---------------------------------------------------------------- Session setup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupScreen(vm: MainViewModel) {
    var mode by rememberSaveable { mutableStateOf(SessionMode.RANDOM) }
    var filter by rememberSaveable { mutableStateOf(MediaFilter.ALL) }
    var month by remember { mutableStateOf<MonthBucket?>(null) }
    var album by remember { mutableStateOf<Album?>(null) }
    var sheet by remember { mutableStateOf<SessionMode?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(20.dp))
            Text("Keep or Sweep", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "Swipe right to keep, left to sweep. Nothing is deleted until you empty the trash.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
            )

            SectionTitle("What do you want to go through?")
            SessionMode.entries.forEach { m ->
                val subtitle = when (m) {
                    SessionMode.MONTH -> month?.let { "${it.label} · ${it.count} items" } ?: m.description
                    SessionMode.ALBUM -> album?.let { "${it.name} · ${it.count} items" } ?: m.description
                    else -> m.description
                }
                ModeRow(
                    icon = when (m) {
                        SessionMode.RANDOM -> Icons.Rounded.Shuffle
                        SessionMode.OLDEST -> Icons.Rounded.History
                        SessionMode.NEWEST -> Icons.Rounded.Update
                        SessionMode.MONTH -> Icons.Rounded.CalendarMonth
                        SessionMode.ALBUM -> Icons.Rounded.PhotoAlbum
                    },
                    title = m.title,
                    subtitle = subtitle,
                    selected = mode == m,
                    chevron = m == SessionMode.MONTH || m == SessionMode.ALBUM,
                ) {
                    mode = m
                    if (m == SessionMode.MONTH) { sheet = m; if (vm.months.isEmpty()) vm.loadMonths() }
                    if (m == SessionMode.ALBUM) { sheet = m; if (vm.albums.isEmpty()) vm.loadAlbums() }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle("Show")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MediaFilter.entries.forEachIndexed { i, f ->
                    SegmentedButton(
                        selected = filter == f,
                        onClick = { filter = f },
                        shape = SegmentedButtonDefaults.itemShape(i, MediaFilter.entries.size),
                    ) { Text(f.label) }
                }
            }
            if (vm.trash.isNotEmpty()) {
                Text(
                    "${vm.trash.size} item${if (vm.trash.size == 1) "" else "s"} waiting in the trash.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        val ready = when (mode) {
            SessionMode.MONTH -> month != null
            SessionMode.ALBUM -> album != null
            else -> true
        }
        Button(
            onClick = { vm.startSession(Session(mode, filter, month.takeIf { mode == SessionMode.MONTH }, album.takeIf { mode == SessionMode.ALBUM })) },
            enabled = ready,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) { Text("Start sweeping") }
    }

    if (sheet != null) {
        ModalBottomSheet(onDismissRequest = { sheet = null }) {
            Text(
                if (sheet == SessionMode.MONTH) "Choose a month" else "Choose an album",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            when {
                vm.setupLoading -> Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { CircularProgressIndicator() }
                vm.setupError != null -> Column(Modifier.fillMaxWidth().padding(24.dp)) {
                    Text(vm.setupError!!, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { if (sheet == SessionMode.MONTH) vm.loadMonths() else vm.loadAlbums() }) { Text("Retry") }
                }
                sheet == SessionMode.MONTH -> MonthList(vm.months) { month = it; sheet = null }
                else -> AlbumList(vm.albums, vm.api!!) { album = it; sheet = null }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp),
    )
}

@Composable
private fun ModeRow(icon: ImageVector, title: String, subtitle: String, selected: Boolean, chevron: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceContainer,
        border = if (selected) BorderStroke(1.5.dp, colors.primary) else null,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (selected) colors.primary else colors.onSurfaceVariant)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = colors.onSurfaceVariant)
            else if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = colors.primary)
        }
    }
}

@Composable
private fun MonthList(months: List<MonthBucket>, onPick: (MonthBucket) -> Unit) {
    if (months.isEmpty()) {
        Text("No months found.", Modifier.padding(24.dp)); return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
        var lastYear = -1
        months.forEach { m ->
            if (m.year != lastYear) {
                lastYear = m.year
                item(key = "y${m.year}") {
                    Text(
                        m.year.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
            }
            item(key = m.key) {
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(m) }.padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("${m.count}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AlbumList(albums: List<Album>, api: ImmichApi, onPick: (Album) -> Unit) {
    if (albums.isEmpty()) {
        Text("No albums found.", Modifier.padding(24.dp)); return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
        items(albums, key = { it.id }) { a ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(a) }.padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    a.thumbnailId?.let {
                        AsyncImage(api.thumbnailUrl(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(a.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${a.count} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Swiping

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeScreen(vm: MainViewModel, openTrash: () -> Unit) {
    val session = vm.session ?: return
    val api = vm.api ?: return
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(session.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${vm.reviewed} reviewed · ${vm.swept} swept",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                IconButton(onClick = { vm.endSession() }) { Icon(Icons.Rounded.Close, "End session") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        when {
            vm.queue.isNotEmpty() -> SwipeDeck(
                assets = vm.queue,
                api = api,
                muted = vm.muted,
                onToggleMute = { vm.muted = !vm.muted },
                canUndo = vm.canUndo,
                onUndo = vm::undo,
                onDecide = vm::decide,
                modifier = Modifier.weight(1f),
            )
            vm.error != null -> CenterMessage(
                title = "Couldn't load photos",
                body = vm.error!!,
            ) { Button(onClick = vm::retry) { Text("Retry") } }
            vm.loading || !vm.exhausted -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
            else -> CenterMessage(
                title = "All done!",
                body = if (vm.reviewed == 0) "There's nothing new to review here." else
                    "You reviewed ${vm.reviewed} items and swept ${vm.swept}.",
            ) {
                if (vm.trash.isNotEmpty()) Button(onClick = openTrash) { Text("Review trash (${vm.trash.size})") }
                OutlinedButton(onClick = vm::endSession, modifier = Modifier.padding(top = 8.dp)) { Text("New session") }
                if (vm.canUndo) TextButton(onClick = vm::undo) { Text("Undo last") }
            }
        }
    }
}

@Composable
private fun CenterMessage(title: String, body: String, actions: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
        )
        actions()
    }
}

// ---------------------------------------------------------------- Trash

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun TrashScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val api = vm.api ?: return
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf<Set<String>?>(null) }   // empty set = everything
    val scope = rememberCoroutineScope()
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    // Drop selections that no longer exist (e.g. after delete).
    LaunchedEffect(vm.trash.size) { selected = selected.filterTo(HashSet()) { id -> vm.trash.any { it.id == id } } }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (selecting) "${selected.size} selected" else "Trash") },
            navigationIcon = {
                if (selecting) IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Clear selection") }
            },
            actions = {
                if (selecting) {
                    IconButton(onClick = { vm.restore(selected); selected = emptySet() }) {
                        Icon(Icons.Rounded.RestoreFromTrash, "Restore selected")
                    }
                    IconButton(onClick = { confirm = selected }) {
                        Icon(Icons.Rounded.DeleteForever, "Delete selected", tint = SweepRed)
                    }
                } else if (vm.trash.isNotEmpty()) {
                    TextButton(onClick = { selected = vm.trash.mapTo(HashSet()) { it.id } }) { Text("Select all") }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        if (vm.trash.isEmpty()) {
            CenterMessage("Trash is empty", "Photos you sweep land here. They're only deleted from Immich when you empty the trash.") {}
            return@Column
        }

        Text(
            if (selecting) "Tap to select more, or use the buttons above to restore or delete."
            else "Tap items to restore or delete only some. Deleting moves them to the Immich trash.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(110.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(2.dp),
        ) {
            items(vm.trash, key = { it.id }) { a ->
                val isSel = a.id in selected
                Box(
                    Modifier
                        .padding(2.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(if (isSel) 16.dp else 4.dp))
                        .combinedClickable(onClick = {
                            selected = if (isSel) selected - a.id else selected + a.id
                        })
                        .then(if (isSel) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier),
                ) {
                    AsyncImage(
                        api.thumbnailUrl(a.id), a.fileName, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    if (a.isVideo) {
                        Row(Modifier.align(Alignment.TopEnd).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            a.durationLabel?.let { Text(it, color = Color.White, style = MaterialTheme.typography.labelSmall) }
                            Icon(Icons.Rounded.PlayCircle, null, tint = Color.White, modifier = Modifier.size(18.dp).padding(start = 2.dp))
                        }
                    }
                    if (isSel) {
                        Icon(
                            Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(Color.White, CircleShape),
                        )
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { vm.restore(vm.trash.mapTo(HashSet()) { it.id }) },
                enabled = !vm.deleting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Restore all") }
            Button(
                onClick = { confirm = emptySet() },
                enabled = !vm.deleting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SweepRed, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                if (vm.deleting) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Delete all (${vm.trash.size})")
            }
        }
    }

    confirm?.let { target ->
        val count = if (target.isEmpty()) vm.trash.size else target.size
        AlertDialog(
            onDismissRequest = { confirm = null },
            icon = { Icon(Icons.Rounded.DeleteForever, null, tint = SweepRed) },
            title = { Text("Delete $count item${if (count == 1) "" else "s"}?") },
            text = { Text("They'll be moved to the trash in Immich. You can still restore them there until Immich empties its trash.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        val msg = vm.deleteFromImmich(if (target.isEmpty()) null else target)
                        selected = emptySet()
                        snackbar.showSnackbar(msg)
                    }
                }) { Text("Delete", color = SweepRed) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------- Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    var confirmForget by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings") },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp)) {
            SettingsCard("Server") {
                Text(
                    "Logged in as ${vm.userName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                ConnectionForm(vm, buttonLabel = "Save & test connection") { msg ->
                    scope.launch { snackbar.showSnackbar(msg) }
                }
                TextButton(onClick = { confirmLogout = true }, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Log out")
                }
            }

            SettingsCard("Sweeping") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Remember kept photos", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Photos you keep won't show up again in later sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = vm.rememberKept, onCheckedChange = vm::updateRememberKept)
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Forget kept photos", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${vm.keptCount} remembered",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { confirmForget = true }, enabled = vm.keptCount > 0) { Text("Reset") }
                }
            }

            SettingsCard("About") {
                Text("Keep or Sweep ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Swiped photos stay in this app's trash until you delete them. Deleting moves them to Immich's trash, so they're still recoverable from the Immich web or mobile app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text("Forget kept photos?") },
            text = { Text("All ${vm.keptCount} kept photos can show up again in future sessions.") },
            confirmButton = { TextButton(onClick = { vm.forgetKept(); confirmForget = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text("Cancel") } },
        )
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("Your API key will be removed from this device. The app's trash is kept.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Text(
        title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}
