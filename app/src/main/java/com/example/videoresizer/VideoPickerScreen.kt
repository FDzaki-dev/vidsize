package com.example.videoresizer

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One row of a device video as surfaced by [VideoPickerScreen] below.
 * Deliberately a separate small type from anything in VideoResizer.kt/
 * VideoHistoryStore.kt — this is purely a MediaStore listing row, it never
 * gets persisted anywhere.
 */
private data class DeviceVideo(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val bucketId: String,
    val bucketName: String
)

private data class DeviceFolder(
    val bucketId: String,
    val bucketName: String,
    val itemCount: Int,
    val totalDurationMs: Long,
    val totalSizeBytes: Long,
    val coverVideo: DeviceVideo?
)

private enum class PickerSort(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    NAME_ASC("Nama (A-Z)"),
    SIZE_DESC("Ukuran terbesar")
}

private enum class PickerTab { VIDEOS, FOLDERS }

private fun neededVideoPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_VIDEO
    else android.Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasVideoReadPermission(context: Context): Boolean =
    androidx.core.content.ContextCompat.checkSelfPermission(context, neededVideoPermission()) ==
        PackageManager.PERMISSION_GRANTED

/**
 * Queries every video MediaStore knows about (across all folders/apps —
 * Camera, Download, WhatsApp, etc., matching what the OS Photo Picker
 * itself would surface), newest-first. Read-only; no write permission
 * needed. Runs on IO — a cursor walk over a large library is real disk I/O.
 */
private suspend fun queryDeviceVideos(context: Context): List<DeviceVideo> = withContext(Dispatchers.IO) {
    val results = mutableListOf<DeviceVideo>()
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.WIDTH,
        MediaStore.Video.Media.HEIGHT,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.BUCKET_ID,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME
    )
    runCatching {
        context.contentResolver.query(
            collection, projection, null, null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                results.add(
                    DeviceVideo(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        displayName = cursor.getString(nameCol) ?: "video_$id",
                        durationMs = cursor.getLong(durCol),
                        width = cursor.getInt(wCol),
                        height = cursor.getInt(hCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        dateAddedSec = cursor.getLong(dateCol),
                        bucketId = cursor.getString(bucketIdCol) ?: "",
                        bucketName = cursor.getString(bucketNameCol) ?: "Video"
                    )
                )
            }
        }
    }
    results
}

/**
 * Cache proses untuk pemilih: daftar terakhir tampil seketika (disegarkan diam-diam) dan thumbnail tak didecode ulang.
 */
private object PickerCache {
    private const val THUMB_BYTES = 16 * 1024 * 1024

    @Volatile
    var videos: List<DeviceVideo> = emptyList()

    val thumbs = object : LruCache<Long, Bitmap>(THUMB_BYTES) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }
}

/** Mengisi daftar pemilih lebih awal (saat app dibuka) bila izin sudah ada, sehingga bukaan pertama pun instan. */
internal suspend fun prewarmVideoPicker(context: Context) {
    if (hasVideoReadPermission(context)) PickerCache.videos = queryDeviceVideos(context)
}

private fun formatPickerDuration(ms: Long): String {
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}

private fun formatPickerSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
    else String.format(Locale.US, "%.1f MB", mb)
}

// Indonesian day/month labels ("24 Juli, 2026"), matching the app's existing
// Indonesian-language UI strings rather than the device's raw locale.
// SimpleDateFormat TIDAK thread-safe: satu instance per thread (ThreadLocal) agar aman bila pemanggil berpindah
// thread (temuan SpotBugs STCAL_INVOKE_ON_STATIC_DATE_FORMAT_INSTANCE run #4). WAJIB java.lang.ThreadLocal penuh:
// `import androidx.compose.runtime.*` membayangi nama `ThreadLocal` dengan versi internal Compose (build run #5 gagal).
private val pickerDateFormat = object : java.lang.ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMMM, yyyy", Locale("in", "ID"))
}
private fun formatPickerDate(epochSec: Long): String =
    runCatching { pickerDateFormat.get()?.format(Date(epochSec * 1000)) }.getOrNull() ?: "-"

private fun sortedVideos(videos: List<DeviceVideo>, sort: PickerSort): List<DeviceVideo> = when (sort) {
    PickerSort.NEWEST -> videos.sortedByDescending { it.dateAddedSec }
    PickerSort.OLDEST -> videos.sortedBy { it.dateAddedSec }
    PickerSort.NAME_ASC -> videos.sortedBy { it.displayName.lowercase(Locale.ROOT) }
    PickerSort.SIZE_DESC -> videos.sortedByDescending { it.sizeBytes }
}

private fun buildFolders(videos: List<DeviceVideo>): List<DeviceFolder> =
    videos.groupBy { it.bucketId to it.bucketName }
        .map { (key, items) ->
            DeviceFolder(
                bucketId = key.first,
                bucketName = key.second,
                itemCount = items.size,
                totalDurationMs = items.sumOf { it.durationMs },
                totalSizeBytes = items.sumOf { it.sizeBytes },
                coverVideo = items.maxByOrNull { it.dateAddedSec }
            )
        }
        .sortedBy { it.bucketName.lowercase(Locale.ROOT) }

/**
 * Thumbnail for one row — loaded lazily per row (only while it's actually
 * composed in the LazyColumn) via MediaStore's own thumbnail machinery
 * rather than decoding a full-resolution frame: `loadThumbnail` on API 29+,
 * the older `Thumbnails` table below that (minSdk is 24). Same "hand-rolled,
 * no image-loading library" convention as [AsyncThumbnail] elsewhere in
 * this app — a picker screen showing dozens of rows is exactly the kind of
 * place Coil/Glide would normally earn their keep, but one more dependency
 * for this alone isn't worth it while everything else in the app already
 * gets by without one.
 */
@Composable
private fun VideoRowThumbnail(uri: Uri, id: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(id) { mutableStateOf(PickerCache.thumbs.get(id)) }
    LaunchedEffect(id) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(uri, Size(200, 200), null) }.getOrNull()
        }
        if (loaded != null) PickerCache.thumbs.put(id, loaded)
        bitmap = loaded
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Icon(
                Icons.Filled.MovieFilter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun VideoRow(video: DeviceVideo, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoRowThumbnail(uri = video.uri, id = video.id, modifier = Modifier.size(64.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Batch 134: nama berkas membungkus penuh (dulu satu baris + "…" memotong nama video yang panjang).
                Text(
                    video.displayName,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${formatPickerDuration(video.durationMs)} • ${video.width}×${video.height}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${formatPickerDate(video.dateAddedSec)} • ${formatPickerSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

@Composable
private fun FolderRow(folder: DeviceFolder, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val cover = folder.coverVideo
            if (cover != null) {
                VideoRowThumbnail(uri = cover.uri, id = cover.id, modifier = Modifier.size(64.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    folder.bucketName,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${folder.itemCount} item • ${formatPickerDuration(folder.totalDurationMs)} • ${formatPickerSize(folder.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

@Composable
private fun PermissionRequestPanel(onGrant: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("Izin akses video diperlukan", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(
            "Vidsize perlu izin membaca video di perangkatmu supaya bisa menampilkan daftar video di sini.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(20.dp))
        PickerButton(onClick = onGrant) { Text("Izinkan akses") }
    }
}

@Composable
private fun PickerEmptyState(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/**
 * Batch 134: judul app bar pemilih (bertinggi tetap) tak pernah dipotong "…": satu baris, huruf dikecilkan bertahap sampai 72%;
 * bila masih tak muat, batas baris dilepas supaya seluruh nama folder tetap tampil. Salinan lokal karena berkas ini sengaja MANDIRI
 * (ArchUnit: tak boleh bergantung ke berkas proyek lain, termasuk `ui.theme.FitText`).
 */
@Composable
private fun PickerFitTitle(title: String) {
    val fontScale = LocalDensity.current.fontScale
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val style = LocalTextStyle.current
    var scale by remember(title, style, fontScale, screenWidthDp) { mutableFloatStateOf(1f) }
    var unbounded by remember(title, style, fontScale, screenWidthDp) { mutableStateOf(false) }
    val baseSize = style.fontSize
    Text(
        title,
        fontWeight = FontWeight.SemiBold,
        style = if (baseSize.isSpecified && scale < 1f) style.copy(fontSize = baseSize * scale) else style,
        maxLines = if (unbounded) Int.MAX_VALUE else 1,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && !unbounded) {
                if (baseSize.isSpecified && scale > PICKER_TITLE_MIN_SCALE) {
                    scale = (scale * PICKER_TITLE_STEP).coerceAtLeast(PICKER_TITLE_MIN_SCALE)
                } else {
                    unbounded = true
                }
            }
        }
    )
}

private const val PICKER_TITLE_MIN_SCALE = 0.72f
private const val PICKER_TITLE_STEP = 0.9f

/**
 * Full-screen in-app video picker — replaces the OS Photo Picker
 * (`ActivityResultContracts.PickVisualMedia`) for this app's own "pick a
 * source video" flows (ResizerScreen + GifScreen).
 *
 * Batch 13: added because the system Photo Picker's look (grid tiles,
 * "Video"/"Koleksi" tabs) is OEM-themed and outside this app's control —
 * the user wanted a list-style browser instead (thumbnail + filename +
 * duration + resolution + date + size per row, with a Videos/Folders
 * split), closer to a reference file-manager-style picker. Queries
 * MediaStore directly, so it needs READ_MEDIA_VIDEO/READ_EXTERNAL_STORAGE
 * — already declared in the manifest — rather than any new permission.
 *
 * Both an explicit "Batal" text action and the back arrow/system-back
 * cancel out of this screen without picking anything, per the user's
 * request for a clear way back out after a wrong tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoPickerScreen(
    onVideoSelected: (Uri) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember { mutableStateOf(hasVideoReadPermission(context)) }
    var isLoading by remember { mutableStateOf(PickerCache.videos.isEmpty()) }
    var allVideos by remember { mutableStateOf(PickerCache.videos) }
    var tab by remember { mutableStateOf(PickerTab.VIDEOS) }
    var sort by remember { mutableStateOf(PickerSort.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var openFolder by remember { mutableStateOf<DeviceFolder?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    suspend fun reload() {
        isLoading = allVideos.isEmpty()
        val fresh = queryDeviceVideos(context)
        PickerCache.videos = fresh
        allVideos = fresh
        isLoading = false
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) reload() else isLoading = false
    }

    // Back press steps out of an open folder first, only cancelling the
    // whole picker once already at the root — normal file-browser behavior
    // rather than always exiting outright on the first back press.
    BackHandler(enabled = true) {
        if (openFolder != null) openFolder = null else onCancel()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // Batch 74 (guard edge-to-edge): layar ini menimpa seluruh jendela (bukan di dalam Scaffold), jadi inset navigation
        // bar (bawah + sisi) dipasang di sini; inset status bar ditangani TopAppBar (windowInsets bawaan M3).
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
            TopAppBar(
                title = { PickerFitTitle(openFolder?.bucketName ?: "Pilih Video") },
                navigationIcon = {
                    PickerButton(onClick = { if (openFolder != null) openFolder = null else onCancel() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    PickerButton(onClick = { scope.launch { reload() } }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang")
                    }
                    Box {
                        PickerButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Urutkan")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            PickerSort.entries.forEach { option ->
                                // Baris sendiri (bukan DropdownMenuItem): tekan = relief lewat `LocalIndication`.
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { sort = option; showSortMenu = false }
                                        .defaultMinSize(minWidth = 180.dp, minHeight = 48.dp)
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(option.label, modifier = Modifier.weight(1f, fill = false))
                                    if (sort == option) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(start = 12.dp))
                                }
                            }
                        }
                    }
                    // Explicit, always-visible cancel action — separate from
                    // the back arrow so "I picked the wrong video / opened
                    // this by accident" always has one unambiguous, clearly
                    // labeled way out regardless of whether a folder is open.
                    PickerButton(onClick = onCancel) { Text("Batal") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )

            if (openFolder == null) {
                TabRow(
                    selectedTabIndex = tab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = tab == PickerTab.VIDEOS,
                        onClick = { tab = PickerTab.VIDEOS },
                        text = { Text("Video") },
                        icon = { Icon(Icons.Filled.PlayCircleOutline, contentDescription = null) }
                    )
                    Tab(
                        selected = tab == PickerTab.FOLDERS,
                        onClick = { tab = PickerTab.FOLDERS },
                        text = { Text("Folder") },
                        icon = { Icon(Icons.Filled.Folder, contentDescription = null) }
                    )
                }
            }

            when {
                !hasPermission -> PermissionRequestPanel(onGrant = { permissionLauncher.launch(neededVideoPermission()) })
                isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> {
                    val folder = openFolder
                    if (folder != null || tab == PickerTab.VIDEOS) {
                        val sortedList = remember(allVideos, folder, sort) {
                            val list = if (folder != null) allVideos.filter { it.bucketId == folder.bucketId } else allVideos
                            sortedVideos(list, sort)
                        }
                        if (sortedList.isEmpty()) {
                            PickerEmptyState("Tidak ada video ditemukan.")
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(sortedList, key = { it.id }) { video ->
                                    VideoRow(video = video, onClick = { onVideoSelected(video.uri) })
                                }
                            }
                        }
                    } else {
                        val folders = remember(allVideos) { buildFolders(allVideos) }
                        if (folders.isEmpty()) {
                            PickerEmptyState("Tidak ada folder video ditemukan.")
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(folders, key = { it.bucketId }) { f ->
                                    FolderRow(folder = f, onClick = { openFolder = f })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Batch 154: tombol tanpa riak Material; tekan = relief lewat `LocalIndication` dari tema. */
@Composable
private fun PickerButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.primary
        ) { content() }
    }
}
