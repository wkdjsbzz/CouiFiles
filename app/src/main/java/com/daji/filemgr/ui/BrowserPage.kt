package com.daji.filemgr.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.daji.filemgr.Clip
import com.daji.filemgr.EntryAction
import com.daji.filemgr.FileEntry
import com.daji.filemgr.SortMode
import com.daji.filemgr.extensionOf
import com.daji.filemgr.filterEntries
import com.daji.filemgr.findActivity
import com.daji.filemgr.formatSize
import com.daji.filemgr.formatTime
import com.daji.filemgr.listDirectory
import com.daji.filemgr.mimeOf
import com.daji.filemgr.pasteInto
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.FloatingActionButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarSearchState
import io.github.suqi8.coui.kmp.basic.topAppBarSearchContent
import io.github.suqi8.coui.kmp.basic.topAppBarSearchResults
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.effect.LocalCOUIMaterialEffectEnabled
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.AddFolder
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Cut
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.Forward
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Layers
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Music
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Paste
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Rename
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.icon.extended.Sort
import io.github.suqi8.coui.kmp.icon.extended.Store
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.menu.OverlayIconDropdownMenu
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayInputDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.rememberCOUIFlingBehavior
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File as JFile

private const val CHUNK_SIZE = 40

@Composable
fun BrowserPage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val rootPath = remember { Environment.getExternalStorageDirectory().absolutePath }
    val stackSaver = listSaver<List<String>, String>(save = { it }, restore = { it })

    var stack by rememberSaveable(stateSaver = stackSaver) { mutableStateOf(listOf(rootPath)) }
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    var ascending by rememberSaveable { mutableStateOf(true) }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var reloadTick by remember { mutableIntStateOf(0) }

    var granted by remember { mutableStateOf(hasStorageAccess()) }
    var entries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var clipboard by remember { mutableStateOf<Clip?>(null) }

    var showNewFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }
    var infoTarget by remember { mutableStateOf<FileEntry?>(null) }

    val currentPath = stack.last()
    val sortMode = SortMode.entries[sortIndex.coerceIn(0, SortMode.entries.lastIndex)]
    val pageListState = rememberLazyListState()
    val searchState = rememberTopAppBarSearchState(active = searching)

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasStorageAccess()
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    LaunchedEffect(currentPath, showHidden, sortMode, ascending, granted, reloadTick) {
        if (!granted) {
            entries = emptyList()
            return@LaunchedEffect
        }
        loading = true
        entries = withContext(Dispatchers.IO) {
            runCatching { listDirectory(JFile(currentPath), showHidden, sortMode, ascending) }
                .getOrDefault(emptyList())
        }
        loading = false
    }

    LaunchedEffect(currentPath) { pageListState.scrollToItem(0) }

    BackHandler(enabled = stack.size > 1) { stack = stack.dropLast(1) }

    val goUp: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) }
    val toast: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }

    val onOpen: (FileEntry) -> Unit = { entry ->
        if (entry.isDir) {
            stack = stack + entry.file.absolutePath
        } else {
            val intent = openIntent(context, entry.file)
            if (intent == null) {
                toast(context.getString(com.daji.filemgr.R.string.toast_open_failed))
            } else {
                runCatching { context.startActivity(intent) }
                    .onFailure { toast(context.getString(com.daji.filemgr.R.string.toast_open_failed)) }
            }
        }
    }

    val onAction: (FileEntry, EntryAction) -> Unit = { entry, action ->
        when (action) {
            EntryAction.Open -> onOpen(entry)
            EntryAction.Rename -> {
                renameTarget = entry
                renameText = entry.name
            }
            EntryAction.Copy -> {
                clipboard = Clip(listOf(entry.file.absolutePath), false)
                toast(context.getString(com.daji.filemgr.R.string.toast_copied))
            }
            EntryAction.Cut -> {
                clipboard = Clip(listOf(entry.file.absolutePath), true)
                toast(context.getString(com.daji.filemgr.R.string.toast_cut))
            }
            EntryAction.Share -> {
                val intent = shareIntent(context, entry.file)
                if (intent != null) {
                    runCatching { context.startActivity(Intent.createChooser(intent, entry.name)) }
                }
            }
            EntryAction.Delete -> deleteTarget = entry
            EntryAction.Properties -> infoTarget = entry
        }
    }

    val paste: () -> Unit = {
        val clip = clipboard
        if (clip == null) {
            toast(context.getString(com.daji.filemgr.R.string.toast_clip_empty))
        } else {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    pasteInto(clip.paths, JFile(currentPath), clip.move)
                }
                clipboard = null
                reloadTick++
                snackbar.showSnackbar(
                    if (count > 0) {
                        context.getString(
                            if (clip.move) {
                                com.daji.filemgr.R.string.toast_paste_done
                            } else {
                                com.daji.filemgr.R.string.toast_copy_done
                            },
                            count,
                        )
                    } else {
                        context.getString(com.daji.filemgr.R.string.toast_paste_failed)
                    }
                )
            }
        }
    }

    val createFolder: () -> Unit = {
        val name = newFolderName.trim()
        val parent = JFile(currentPath)
        when {
            name.isEmpty() -> toast(context.getString(com.daji.filemgr.R.string.toast_name_empty))
            JFile(parent, name).exists() -> toast(context.getString(com.daji.filemgr.R.string.toast_name_exists))
            else -> {
                showNewFolder = false
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { JFile(parent, name).mkdirs() }
                    reloadTick++
                    snackbar.showSnackbar(
                        context.getString(
                            if (ok) {
                                com.daji.filemgr.R.string.toast_create_done
                            } else {
                                com.daji.filemgr.R.string.toast_create_failed
                            }
                        )
                    )
                }
            }
        }
    }

    val doRename: () -> Unit = {
        val target = renameTarget
        val name = renameText.trim()
        when {
            target == null -> Unit
            name.isEmpty() -> toast(context.getString(com.daji.filemgr.R.string.toast_name_empty))
            name == target.name -> renameTarget = null
            JFile(target.file.parentFile, name).exists() ->
                toast(context.getString(com.daji.filemgr.R.string.toast_name_exists))
            else -> {
                renameTarget = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        target.file.renameTo(JFile(target.file.parentFile, name))
                    }
                    reloadTick++
                    snackbar.showSnackbar(
                        context.getString(
                            if (ok) {
                                com.daji.filemgr.R.string.toast_rename_done
                            } else {
                                com.daji.filemgr.R.string.toast_rename_failed
                            }
                        )
                    )
                }
            }
        }
    }

    val doDelete: () -> Unit = {
        val target = deleteTarget
        deleteTarget = null
        if (target != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { target.file.deleteRecursively() }
                reloadTick++
                snackbar.showSnackbar(
                    context.getString(
                        if (ok) {
                            com.daji.filemgr.R.string.toast_delete_done
                        } else {
                            com.daji.filemgr.R.string.toast_delete_failed
                        }
                    )
                )
            }
        }
    }

    val isRoot = currentPath == rootPath
    val title = if (isRoot) stringResource(com.daji.filemgr.R.string.title_root) else JFile(currentPath).name
    val subtitle = if (isRoot) {
        ""
    } else {
        currentPath.removePrefix(rootPath).ifEmpty { "/" }
    }
    val filtered = remember(entries, query) { filterEntries(entries, query) }

    CouiPageScaffold(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        onBack = if (stack.size > 1) goUp else null,
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
        actions = {
            if (granted) {
                OverlayIconDropdownMenu(
                    entries = listOf(
                        DropdownEntry(
                            title = stringResource(com.daji.filemgr.R.string.action_sort),
                            items = listOf(
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.sort_name),
                                    selected = sortMode == SortMode.Name,
                                    onClick = { sortIndex = SortMode.Name.ordinal },
                                ),
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.sort_size),
                                    selected = sortMode == SortMode.Size,
                                    onClick = { sortIndex = SortMode.Size.ordinal },
                                ),
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.sort_date),
                                    selected = sortMode == SortMode.Modified,
                                    onClick = { sortIndex = SortMode.Modified.ordinal },
                                ),
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.sort_type),
                                    selected = sortMode == SortMode.Type,
                                    onClick = { sortIndex = SortMode.Type.ordinal },
                                ),
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.sort_ascending),
                                    selected = ascending,
                                    onClick = { ascending = true },
                                ),
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.sort_descending),
                                    selected = !ascending,
                                    onClick = { ascending = false },
                                ),
                                DropdownItem(
                                    text = stringResource(com.daji.filemgr.R.string.action_show_hidden),
                                    selected = showHidden,
                                    onClick = { showHidden = !showHidden },
                                ),
                            ),
                        )
                    ),
                    content = {
                        Icon(
                            imageVector = COUIIcons.Sort,
                            contentDescription = stringResource(com.daji.filemgr.R.string.action_sort),
                            modifier = Modifier.size(24.dp),
                        )
                    },
                )
                if (clipboard != null) {
                    IconButton(onClick = paste) {
                        Icon(
                            imageVector = COUIIcons.Paste,
                            contentDescription = stringResource(com.daji.filemgr.R.string.action_paste),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        },
        topBarBottomContent = {
            if (granted) {
                TopAppBarSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    expanded = searching,
                    onExpandedChange = {
                        searching = it
                        if (!it) query = ""
                    },
                    cancelText = stringResource(com.daji.filemgr.R.string.common_cancel),
                    label = stringResource(com.daji.filemgr.R.string.search_hint),
                )
            }
        },
        topBarSearchState = searchState,
        snackbarHostState = snackbar,
        floatingActionButton = {
            if (granted) {
                FloatingActionButton(
                    onClick = {
                        newFolderName = ""
                        showNewFolder = true
                    },
                ) {
                    Icon(
                        imageVector = COUIIcons.AddFolder,
                        contentDescription = stringResource(com.daji.filemgr.R.string.action_new_folder),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
    ) { pageScope ->
        Box(Modifier.fillMaxSize()) {
            if (!granted) {
                EmptyState(
                    title = stringResource(com.daji.filemgr.R.string.permission_title),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    subtitle = stringResource(com.daji.filemgr.R.string.permission_summary),
                    actionText = stringResource(com.daji.filemgr.R.string.permission_grant),
                    onActionClick = { requestStorageAccess(context) },
                )
            } else {
                if (searchState.isContentVisible) {
                    LazyColumn(
                        state = pageListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .couiPageScroll(pageScope)
                            .topAppBarSearchContent(searchState),
                        contentPadding = pageScope.contentPadding,
                        flingBehavior = rememberCOUIFlingBehavior(),
                    ) {
                        if (entries.isEmpty() && !loading) {
                            item(key = "empty") {
                                EmptyState(
                                    title = stringResource(com.daji.filemgr.R.string.empty_title),
                                    modifier = Modifier.fillParentMaxHeight(0.7f).padding(horizontal = 24.dp),
                                    subtitle = stringResource(com.daji.filemgr.R.string.empty_subtitle),
                                )
                            }
                        } else {
                            item(key = "count") {
                                SmallTitle(
                                    text = stringResource(
                                        com.daji.filemgr.R.string.item_dir_summary,
                                        entries.size,
                                    ),
                                )
                            }
                            fileChunks(entries, onOpen, onAction)
                        }
                    }
                }
                if (searchState.isResultsVisible) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .couiPageScroll(pageScope)
                            .topAppBarSearchResults(searchState),
                        contentPadding = pageScope.contentPadding,
                        flingBehavior = rememberCOUIFlingBehavior(),
                    ) {
                        if (filtered.isEmpty()) {
                            item(key = "search-empty") {
                                EmptyState(
                                    title = stringResource(com.daji.filemgr.R.string.search_empty_title),
                                    modifier = Modifier.fillParentMaxHeight(0.7f).padding(horizontal = 24.dp),
                                    subtitle = stringResource(com.daji.filemgr.R.string.search_empty_subtitle),
                                )
                            }
                        } else {
                            fileChunks(filtered, onOpen, onAction)
                        }
                    }
                }
            }

            val blur = panelBlur(MaterialBlurDefaults::dialog)

            OverlayInputDialog(
                show = showNewFolder,
                value = newFolderName,
                onValueChange = { newFolderName = it },
                title = stringResource(com.daji.filemgr.R.string.dialog_new_folder),
                label = stringResource(com.daji.filemgr.R.string.dialog_label_name),
                backgroundModifier = blur?.backgroundModifier ?: Modifier,
                backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
                materialStroke = blur != null,
                negative = DialogButtonBarAction(
                    text = stringResource(com.daji.filemgr.R.string.common_cancel),
                    onClick = { showNewFolder = false },
                ),
                positive = DialogButtonBarAction(
                    text = stringResource(com.daji.filemgr.R.string.common_confirm),
                    enabled = newFolderName.isNotBlank(),
                    onClick = createFolder,
                ),
                onDismissRequest = { showNewFolder = false },
            )

            OverlayInputDialog(
                show = renameTarget != null,
                value = renameText,
                onValueChange = { renameText = it },
                title = stringResource(com.daji.filemgr.R.string.dialog_rename),
                label = stringResource(com.daji.filemgr.R.string.dialog_label_name),
                backgroundModifier = blur?.backgroundModifier ?: Modifier,
                backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
                materialStroke = blur != null,
                negative = DialogButtonBarAction(
                    text = stringResource(com.daji.filemgr.R.string.common_cancel),
                    onClick = { renameTarget = null },
                ),
                positive = DialogButtonBarAction(
                    text = stringResource(com.daji.filemgr.R.string.common_confirm),
                    enabled = renameText.isNotBlank(),
                    onClick = doRename,
                ),
                onDismissRequest = { renameTarget = null },
            )

            val deleting = deleteTarget
            OverlayDialog(
                show = deleting != null,
                title = stringResource(com.daji.filemgr.R.string.dialog_delete_title),
                summary = deleting?.let {
                    stringResource(com.daji.filemgr.R.string.dialog_delete_summary, it.name)
                },
                backgroundModifier = blur?.backgroundModifier ?: Modifier,
                backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
                materialStroke = blur != null,
                onDismissRequest = { deleteTarget = null },
            ) {
                DialogButtonBar(
                    negative = DialogButtonBarAction(
                        text = stringResource(com.daji.filemgr.R.string.common_cancel),
                        onClick = { deleteTarget = null },
                    ),
                    positive = null,
                    neutral = DialogButtonBarAction(
                        text = stringResource(com.daji.filemgr.R.string.action_delete),
                        onClick = doDelete,
                    ),
                )
            }

            val info = infoTarget
            OverlayDialog(
                show = info != null,
                title = info?.name,
                backgroundModifier = blur?.backgroundModifier ?: Modifier,
                backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
                materialStroke = blur != null,
                onDismissRequest = { infoTarget = null },
            ) {
                Column(Modifier.fillMaxWidth()) {
                    if (info != null) {
                        InfoRow(
                            label = stringResource(com.daji.filemgr.R.string.prop_path),
                            value = info.file.absolutePath,
                        )
                        InfoRow(
                            label = stringResource(com.daji.filemgr.R.string.prop_type),
                            value = if (info.isDir) {
                                stringResource(com.daji.filemgr.R.string.type_folder)
                            } else {
                                mimeOf(info.file)
                            },
                        )
                        if (info.isDir) {
                            InfoRow(
                                label = stringResource(com.daji.filemgr.R.string.prop_items),
                                value = info.childCount.toString(),
                            )
                        } else {
                            InfoRow(
                                label = stringResource(com.daji.filemgr.R.string.prop_size),
                                value = formatSize(info.size),
                            )
                        }
                        InfoRow(
                            label = stringResource(com.daji.filemgr.R.string.prop_modified),
                            value = formatTime(info.lastModified),
                        )
                    }
                    DialogButtonBar(
                        negative = null,
                        positive = DialogButtonBarAction(
                            text = stringResource(com.daji.filemgr.R.string.common_ok),
                            recommended = true,
                            onClick = { infoTarget = null },
                        ),
                    )
                }
            }
        }
    }
}

/** Emits the folder as COUI cards of rows, chunked so a huge folder stays lazy. */
private fun LazyListScope.fileChunks(
    entries: List<FileEntry>,
    onOpen: (FileEntry) -> Unit,
    onAction: (FileEntry, EntryAction) -> Unit,
) {
    if (entries.isEmpty()) return
    entries.chunked(CHUNK_SIZE).forEachIndexed { index, chunk ->
        item(key = "chunk-$index") {
            Card(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                CardListGroup {
                    chunk.forEach { entry ->
                        item(key = entry.file.absolutePath) {
                            FileRow(
                                entry = entry,
                                onOpen = { onOpen(entry) },
                                onAction = { onAction(entry, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileRow(
    entry: FileEntry,
    onOpen: () -> Unit,
    onAction: (EntryAction) -> Unit,
) {
    val colors = COUITheme.colorScheme
    val summary = if (entry.isDir) {
        stringResource(com.daji.filemgr.R.string.item_dir_summary, entry.childCount)
    } else {
        stringResource(
            com.daji.filemgr.R.string.item_file_summary,
            formatSize(entry.size),
            formatTime(entry.lastModified),
        )
    }
    BasicComponent(
        title = entry.name,
        summary = summary,
        startAction = {
            Icon(
                imageVector = iconOf(entry),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = colors.primary,
            )
        },
        endActions = {
            // A row button sits inside the page recording, so the COUI top-bar button material
            // would sample the page it is drawn on; keep it a plain icon button instead.
            CompositionLocalProvider(LocalCOUIMaterialEffectEnabled provides false) {
                OverlayIconDropdownMenu(
                    entries = listOf(DropdownEntry(items = rowMenu(entry, onAction))),
                    content = {
                        Icon(
                            imageVector = COUIIcons.More,
                            contentDescription = stringResource(com.daji.filemgr.R.string.action_more),
                            modifier = Modifier.size(24.dp),
                            tint = colors.labelSecondary,
                        )
                    },
                )
            }
        },
        onClick = onOpen,
    )
}

@Composable
private fun rowMenu(entry: FileEntry, onAction: (EntryAction) -> Unit): List<DropdownItem> = buildList {
    if (!entry.isDir) {
        add(
            DropdownItem(
                text = stringResource(com.daji.filemgr.R.string.action_open),
                icon = { modifier -> Icon(COUIIcons.Forward, contentDescription = null, modifier = modifier) },
                onClick = { onAction(EntryAction.Open) },
            )
        )
    }
    add(
        DropdownItem(
            text = stringResource(com.daji.filemgr.R.string.action_rename),
            icon = { modifier -> Icon(COUIIcons.Rename, contentDescription = null, modifier = modifier) },
            onClick = { onAction(EntryAction.Rename) },
        )
    )
    add(
        DropdownItem(
            text = stringResource(com.daji.filemgr.R.string.action_copy),
            icon = { modifier -> Icon(COUIIcons.Copy, contentDescription = null, modifier = modifier) },
            onClick = { onAction(EntryAction.Copy) },
        )
    )
    add(
        DropdownItem(
            text = stringResource(com.daji.filemgr.R.string.action_cut),
            icon = { modifier -> Icon(COUIIcons.Cut, contentDescription = null, modifier = modifier) },
            onClick = { onAction(EntryAction.Cut) },
        )
    )
    if (!entry.isDir) {
        add(
            DropdownItem(
                text = stringResource(com.daji.filemgr.R.string.action_share),
                icon = { modifier -> Icon(COUIIcons.Share, contentDescription = null, modifier = modifier) },
                onClick = { onAction(EntryAction.Share) },
            )
        )
    }
    add(
        DropdownItem(
            text = stringResource(com.daji.filemgr.R.string.action_delete),
            icon = { modifier -> Icon(COUIIcons.Delete, contentDescription = null, modifier = modifier) },
            alert = true,
            onClick = { onAction(EntryAction.Delete) },
        )
    )
    add(
        DropdownItem(
            text = stringResource(com.daji.filemgr.R.string.action_properties),
            icon = { modifier -> Icon(COUIIcons.Info, contentDescription = null, modifier = modifier) },
            onClick = { onAction(EntryAction.Properties) },
        )
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = COUITheme.textStyles.bodyM,
            color = COUITheme.colorScheme.labelSecondary,
            modifier = Modifier.width(88.dp),
        )
        Text(
            text = value,
            style = COUITheme.textStyles.bodyM,
            color = COUITheme.colorScheme.labelPrimary,
        )
    }
}

private fun iconOf(entry: FileEntry): ImageVector {
    if (entry.isDir) return COUIIcons.Folder
    return when (extensionOf(entry.name)) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "avif" -> COUIIcons.Image
        "mp3", "flac", "wav", "aac", "ogg", "m4a", "amr", "ape", "opus" -> COUIIcons.Music
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "ts", "flv", "m4v" -> COUIIcons.Play
        "apk", "apks", "xapk", "apkm" -> COUIIcons.Store
        "zip", "rar", "7z", "tar", "gz", "xz", "bz2", "zst" -> COUIIcons.Layers
        else -> COUIIcons.Notes
    }
}

private fun hasStorageAccess(): Boolean = Environment.isExternalStorageManager()

private fun requestStorageAccess(context: Context) {
    val packageUri = Uri.parse("package:${context.packageName}")
    val intents = listOf(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri),
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
    )
    intents.forEach { intent ->
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onSuccess { return }
    }
}

private fun openIntent(context: Context, file: JFile): Intent? = runCatching {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeOf(file))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}.getOrNull()

private fun shareIntent(context: Context, file: JFile): Intent? = runCatching {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    Intent(Intent.ACTION_SEND).apply {
        type = mimeOf(file)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}.getOrNull()
