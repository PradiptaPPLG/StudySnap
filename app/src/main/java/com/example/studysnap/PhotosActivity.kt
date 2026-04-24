package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.Manifest
import android.app.AlertDialog
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.github.chrisbanes.photoview.PhotoView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- Pin Helper using SharedPreferences ---
private const val PREFS_PINNED = "studysnap_pinned_photos"
private const val MAX_PINS = 4

private fun getPinnedPhotos(context: Context, subject: String): List<String> {
    val prefs = context.getSharedPreferences(PREFS_PINNED, Context.MODE_PRIVATE)
    val raw = prefs.getString("pinned_$subject", "") ?: ""
    return if (raw.isBlank()) emptyList() else raw.split("|")
}

private fun savePinnedPhotos(context: Context, subject: String, pinned: List<String>) {
    val prefs = context.getSharedPreferences(PREFS_PINNED, Context.MODE_PRIVATE)
    prefs.edit().putString("pinned_$subject", pinned.joinToString("|")).apply()
}

private fun addPin(context: Context, subject: String, fileName: String): Boolean {
    val current = getPinnedPhotos(context, subject).toMutableList()
    if (current.contains(fileName)) return true // already pinned
    if (current.size < MAX_PINS) {
        current.add(fileName)
        savePinnedPhotos(context, subject, current)
        return true
    }
    return false // full
}

private fun replacePinOldest(context: Context, subject: String, fileName: String) {
    val current = getPinnedPhotos(context, subject).toMutableList()
    if (current.isNotEmpty()) current.removeAt(0)
    current.add(fileName)
    savePinnedPhotos(context, subject, current)
}

private fun removePin(context: Context, subject: String, fileName: String) {
    val current = getPinnedPhotos(context, subject).toMutableList()
    current.remove(fileName)
    savePinnedPhotos(context, subject, current)
}

private fun isPinned(context: Context, subject: String, fileName: String): Boolean {
    return getPinnedPhotos(context, subject).contains(fileName)
}

class PhotosActivity : ComponentActivity() {

    private var currentSubject: String? = null
    private var currentPhotoPath: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                com.example.studysnap.activity.ActivityRepository(this@PhotosActivity).recordActivity()
            } catch (e: Exception) { }
        }

        currentSubject = intent.getStringExtra("SUBJECT_NAME")

        setContent {
            val context = LocalContext.current
            var photos by remember { mutableStateOf<List<PhotoMetadata>>(emptyList()) }
            var photoToPreview by remember { mutableStateOf<PhotoMetadata?>(null) }
            var scannedText by remember { mutableStateOf<String?>(null) }
            var showOptionsForMenu by remember { mutableStateOf<PhotoMetadata?>(null) }
            var showReplacePinDialog by remember { mutableStateOf<PhotoMetadata?>(null) }
            // Revision counter to force fresh recomposition after add/delete operations
            var revision by remember { mutableIntStateOf(0) }

            val loadLocalPhotos = {
                val baseDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                if (baseDir != null) {
                    val files = mutableListOf<File>()
                    if (currentSubject != null) {
                        val subjectDir = File(baseDir, currentSubject!!)
                        subjectDir.listFiles { file -> file.extension.equals("jpg", ignoreCase = true) }?.let { files.addAll(it) }
                    } else {
                        baseDir.listFiles { dir -> dir.isDirectory }?.forEach { subDir ->
                            subDir.listFiles { file -> file.extension.equals("jpg", ignoreCase = true) }?.let { files.addAll(it) }
                        }
                        baseDir.listFiles { file -> file.isFile && file.extension.equals("jpg", ignoreCase = true) }?.let { files.addAll(it) }
                    }
                    // Only include files that actually exist on disk right now
                    val formatted = files.filter { it.exists() }.map { file ->
                        PhotoMetadata(
                            id = "", uid = "", subject = currentSubject ?: file.parentFile?.name ?: "Unknown",
                            imageUrl = "", fileName = file.name, createdAt = Date(file.lastModified())
                        )
                    }.distinctBy { it.fileName }.sortedByDescending { it.createdAt }

                    // Sort pinned photos first
                    val subject = currentSubject ?: ""
                    val pinned = getPinnedPhotos(context, subject)
                    val sorted = formatted.sortedWith(compareByDescending<PhotoMetadata> { pinned.contains(it.fileName) }.thenByDescending { it.createdAt })

                    // Always assign a new list instance so Compose detects the change
                    photos = sorted.toList()
                    revision++
                }
            }

            LaunchedEffect(Unit) { loadLocalPhotos() }

            val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == RESULT_OK) {
                    loadLocalPhotos()
                    lifecycleScope.launch(Dispatchers.IO) { try { com.example.studysnap.activity.ActivityRepository(context).recordActivity() } catch(e: Exception) { } }
                }
            }

            val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
                if (uris.isNotEmpty()) {
                    try {
                        val baseDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                        if (baseDir != null) {
                            val subjectDir = File(baseDir, currentSubject ?: "Unknown")
                            if (!subjectDir.exists()) subjectDir.mkdirs()

                            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                            uris.forEachIndexed { index, uri ->
                                val fileName = "JPEG_${timeStamp}_${index}_picked.jpg"
                                val localFile = File(subjectDir, fileName)
                                contentResolver.openInputStream(uri)?.use { input ->
                                    java.io.FileOutputStream(localFile).use { output -> input.copyTo(output) }
                                }
                            }
                            Toast.makeText(context, "${uris.size} foto ditambahkan", Toast.LENGTH_SHORT).show()
                            loadLocalPhotos()
                            lifecycleScope.launch(Dispatchers.IO) { try { com.example.studysnap.activity.ActivityRepository(context).recordActivity() } catch(e: Exception) { } }
                        }
                    } catch (e: Exception) { }
                }
            }

            val requestPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
                if (isGranted) {
                    dispatchTakePictureIntent { intent -> cameraLauncher.launch(intent) }
                } else {
                    Toast.makeText(context, "Camera permission is required to take photos", Toast.LENGTH_SHORT).show()
                }
            }

            PhotosScreen(
                subjectName = currentSubject,
                photos = photos,
                revision = revision,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = {
                    val options = arrayOf("Take Photo", "Choose from Gallery")
                    AlertDialog.Builder(context)
                        .setTitle("Add Photo")
                        .setItems(options) { _, which ->
                            when (which) {
                                0 -> {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                        dispatchTakePictureIntent { intent -> cameraLauncher.launch(intent) }
                                    } else {
                                        requestPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                                1 -> galleryLauncher.launch("image/*")
                            }
                        }.show()
                },
                onPhotoClick = { photoToPreview = it },
                onPhotoLongClick = { showOptionsForMenu = it }
            )

            // --- Long-press options bottom sheet style dialog ---
            if (showOptionsForMenu != null && currentSubject != null) {
                val photo = showOptionsForMenu!!
                val subject = currentSubject ?: ""
                val alreadyPinned = isPinned(context, subject, photo.fileName)

                AlertDialog(
                    onDismissRequest = { showOptionsForMenu = null },
                    title = { Text("Opsi Foto", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            // Pin / Unpin button
                            TextButton(
                                onClick = {
                                    if (alreadyPinned) {
                                        removePin(context, subject, photo.fileName)
                                        Toast.makeText(context, "Sematan dihapus", Toast.LENGTH_SHORT).show()
                                        showOptionsForMenu = null
                                        loadLocalPhotos()
                                    } else {
                                        val success = addPin(context, subject, photo.fileName)
                                        if (success) {
                                            Toast.makeText(context, "Foto disematkan!", Toast.LENGTH_SHORT).show()
                                            showOptionsForMenu = null
                                            loadLocalPhotos()
                                        } else {
                                            // Max pins reached — ask to replace oldest
                                            showReplacePinDialog = photo
                                            showOptionsForMenu = null
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (alreadyPinned) "📌  Lepas Sematan" else "📌  Sematkan",
                                    color = Color(0xFF6366F1),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            HorizontalDivider(color = Color(0xFFE2E8F0))

                            // Delete button
                            TextButton(
                                onClick = {
                                    val baseDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                                    if (baseDir != null) {
                                        val subjectDir = File(baseDir, photo.subject)
                                        var file = File(subjectDir, photo.fileName)
                                        if (!file.exists()) {
                                            val rootFile = File(baseDir, photo.fileName)
                                            if (rootFile.exists()) file = rootFile
                                        }
                                        if (file.exists()) file.delete()
                                        // Also remove pin if it was pinned
                                        removePin(context, subject, photo.fileName)
                                    }
                                    showOptionsForMenu = null
                                    loadLocalPhotos()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "🗑️  Hapus Foto",
                                    color = Color.Red,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showOptionsForMenu = null }) { Text("Batal") }
                    }
                )
            }

            // --- Replace oldest pin confirmation ---
            if (showReplacePinDialog != null && currentSubject != null) {
                val photo = showReplacePinDialog!!
                val subject = currentSubject ?: ""
                AlertDialog(
                    onDismissRequest = { showReplacePinDialog = null },
                    title = { Text("Sematan Penuh", fontWeight = FontWeight.Bold) },
                    text = { Text("Maksimal $MAX_PINS sematan. Ganti sematan paling lama?") },
                    confirmButton = {
                        TextButton(onClick = {
                            replacePinOldest(context, subject, photo.fileName)
                            Toast.makeText(context, "Sematan terlama diganti!", Toast.LENGTH_SHORT).show()
                            showReplacePinDialog = null
                            loadLocalPhotos()
                        }) { Text("Ganti", color = Color(0xFF6366F1)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showReplacePinDialog = null }) { Text("Batal") }
                    }
                )
            }

            // --- Fullscreen Photo Preview ---
            if (photoToPreview != null) {
                val photo = photoToPreview!!
                val localFile = remember(photo.fileName) {
                    val baseDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    if (baseDir != null) {
                        val subjectDir = File(baseDir, photo.subject)
                        val f = File(subjectDir, photo.fileName)
                        if (f.exists()) f
                        else {
                            val rootFile = File(baseDir, photo.fileName)
                            if (rootFile.exists()) rootFile else null
                        }
                    } else null
                }
                
                Dialog(
                    onDismissRequest = { photoToPreview = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        if (localFile != null && localFile.exists()) {
                            AndroidView(
                                factory = { ctx ->
                                    PhotoView(ctx).apply {
                                        // Fill the entire view
                                        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                                    }
                                },
                                update = { view ->
                                    val bitmap = BitmapFactory.decodeFile(localFile.absolutePath)
                                    if (bitmap != null) {
                                        view.setImageBitmap(bitmap)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("Image not found", color = Color.White, modifier = Modifier.align(Alignment.Center))
                        }

                        // Close button — top-left
                        IconButton(
                            onClick = { photoToPreview = null },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(16.dp)
                                .size(40.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Scan Text button — bottom center
                        Button(
                            onClick = {
                                if (localFile != null && localFile.exists()) {
                                    Toast.makeText(context, "Scanning image for text...", Toast.LENGTH_SHORT).show()
                                    try {
                                        val bitmap = BitmapFactory.decodeFile(localFile.absolutePath)
                                        val image = InputImage.fromBitmap(bitmap, 0)
                                        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                                        recognizer.process(image)
                                            .addOnSuccessListener { visionText ->
                                                if (visionText.text.isNotBlank()) scannedText = visionText.text
                                                else Toast.makeText(context, "No text found in this image.", Toast.LENGTH_SHORT).show()
                                            }
                                            .addOnFailureListener { e ->
                                                Toast.makeText(context, "Failed to scan text: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Failed to read image.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 40.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Text("Scan Text", modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            if (scannedText != null) {
                AlertDialog(
                    onDismissRequest = { scannedText = null },
                    title = { Text("Scanned Text") },
                    text = {
                        OutlinedTextField(
                            value = scannedText!!,
                            onValueChange = { scannedText = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 300.dp)
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val query = scannedText!!
                            if (query.isNotBlank()) {
                                val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                                    putExtra(SearchManager.QUERY, query)
                                }
                                context.startActivity(intent)
                            }
                        }) {
                            Text("Search Web")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { scannedText = null }) {
                            Text("Close")
                        }
                    }
                )
            }
        }
    }

    private fun dispatchTakePictureIntent(launch: (Intent) -> Unit) {
        Intent(MediaStore.ACTION_IMAGE_CAPTURE).also { takePictureIntent ->
            takePictureIntent.resolveActivity(packageManager)?.also {
                val photoFile: File? = try {
                    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val baseDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    val subjectDir = File(baseDir, currentSubject ?: "Unknown")
                    if (!subjectDir.exists()) subjectDir.mkdirs()
                    File.createTempFile("JPEG_${timeStamp}_", ".jpg", subjectDir).apply {
                        currentPhotoPath = absolutePath
                    }
                } catch (ex: IOException) { null }
                
                photoFile?.also {
                    val photoURI: Uri = FileProvider.getUriForFile(
                        this,
                        "com.example.studysnap.fileprovider",
                        it
                    )
                    takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI)
                    launch(takePictureIntent)
                }
            } ?: run {
                Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    subjectName: String?,
    photos: List<PhotoMetadata>,
    revision: Int,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onPhotoClick: (PhotoMetadata) -> Unit,
    onPhotoLongClick: (PhotoMetadata) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (subjectName != null) "$subjectName Photos" else "Quick Snap Photos", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        floatingActionButton = {
            if (subjectName != null) {
                FloatingActionButton(
                    onClick = onAddClick,
                    containerColor = Color(0xFF6366F1),
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Photo")
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF1F5F9))
                .padding(paddingValues)
        ) {
            if (photos.isEmpty()) {
                Text(
                    text = "No photos yet",
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(photos, key = { "${it.fileName}_$revision" }) { photo ->
                        PhotoItemCard(
                            photo = photo,
                            isPinned = isPinned(LocalContext.current, subjectName ?: "", photo.fileName),
                            onClick = { onPhotoClick(photo) },
                            onLongClick = { onPhotoLongClick(photo) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoItemCard(
    photo: PhotoMetadata,
    isPinned: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    val context = LocalContext.current
    
    // Resolve file once during composition
    val localFile = remember(photo.fileName, photo.subject) {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        if (baseDir != null) {
            val subjectDir = File(baseDir, photo.subject)
            val f = File(subjectDir, photo.fileName)
            if (f.exists()) f
            else {
                val rootFile = File(baseDir, photo.fileName)
                if (rootFile.exists()) rootFile else null
            }
        } else null
    }

    // Load bitmap via BitmapFactory to avoid Android's ImageView URI caching bug
    val bitmap = remember(photo.fileName, photo.subject) {
        localFile?.let {
            try {
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(it.absolutePath, options)
                val targetWidth = 400
                var sampleSize = 1
                if (options.outWidth > targetWidth) {
                    sampleSize = options.outWidth / targetWidth
                }
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                BitmapFactory.decodeFile(it.absolutePath, decodeOptions)
            } catch (e: Exception) { null }
        }
    }

    Card(
        modifier = Modifier
            .padding(8.dp)
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 150.dp, max = 250.dp)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = photo.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                }
            }

            // Pin badge
            if (isPinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .background(Color(0xFF6366F1), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("📌", fontSize = 12.sp)
                }
            }
            
            // Date overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(8.dp)
            ) {
                Text(
                    text = photo.createdAt?.let { sdf.format(it) } ?: "Unknown Date",
                    color = Color.White,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}
