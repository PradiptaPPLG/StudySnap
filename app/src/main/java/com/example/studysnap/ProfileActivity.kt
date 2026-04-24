package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import java.io.File
import java.io.FileOutputStream

class ProfileActivity : ComponentActivity() {

    private lateinit var firebaseManager: FirebaseManager

    private var pendingCropBitmap: Bitmap? = null
    
    private val profileBitmap = mutableStateOf<Bitmap?>(null)
    private val displayNameState = mutableStateOf("Student")
    private val userEmailState = mutableStateOf("No email")

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { showCropPreview(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        firebaseManager = FirebaseManager()
        
        loadProfileData()

        setContent {
            ProfileScreen(
                bitmap = profileBitmap.value,
                displayName = displayNameState.value,
                email = userEmailState.value,
                onBackClick = { finish() },
                onProfilePhotoClick = { pickImageLauncher.launch("image/*") },
                onSaveNameClick = { newName ->
                    if (newName.isEmpty()) {
                        Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show()
                    } else {
                        saveDisplayName(newName)
                        displayNameState.value = newName
                        Toast.makeText(this, "Name updated! ✨", Toast.LENGTH_SHORT).show()
                    }
                },
                onSettingsClick = { showSettingsDialog() },
                onLogoutClick = { showLogoutDialog() }
            )
        }
    }

    private fun loadProfileData() {
        val email = FirebaseAuth.getInstance().currentUser?.email ?: "No email"
        userEmailState.value = email

        val prefs = getSharedPreferences("UserProfile", Context.MODE_PRIVATE)
        val displayName = prefs.getString("display_name", "Student") ?: "Student"
        displayNameState.value = displayName

        val photoFile = File(filesDir, "profile_photo.jpg")
        if (photoFile.exists()) {
            val decodedBitmap = BitmapFactory.decodeFile(photoFile.absolutePath)
            if (decodedBitmap != null) {
                profileBitmap.value = decodedBitmap
            }
        }
    }

    private fun showCropPreview(imageUri: Uri) {
        try {
            val inputStream = contentResolver.openInputStream(imageUri) ?: return
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            if (originalBitmap == null) {
                Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show()
                return
            }

            val croppedBitmap = centerCropToSquare(originalBitmap)
            pendingCropBitmap = croppedBitmap

            val ivPreview = ImageView(this).apply {
                setImageBitmap(croppedBitmap)
                adjustViewBounds = true
                setPadding(32, 32, 32, 32)
            }

            val dialog = AlertDialog.Builder(this, com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                .setTitle("Preview")
                .setMessage("Use this photo as your profile picture?")
                .setView(ivPreview)
                .setCancelable(false)
                .setPositiveButton("Save") { dlg, _ ->
                    pendingCropBitmap?.let { bitmap ->
                        saveProfilePhoto(bitmap)
                        profileBitmap.value = bitmap
                        Toast.makeText(this, "Profile photo updated! 📸", Toast.LENGTH_SHORT).show()
                    }
                    dlg.dismiss()
                }
                .setNegativeButton("Cancel") { dlg, _ ->
                    pendingCropBitmap = null
                    dlg.dismiss()
                }
                .create()

            dialog.show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun centerCropToSquare(source: Bitmap): Bitmap {
        val size = minOf(source.width, source.height)
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2
        val cropped = Bitmap.createBitmap(source, x, y, size, size)
        return Bitmap.createScaledBitmap(cropped, 512, 512, true)
    }

    private fun saveProfilePhoto(bitmap: Bitmap) {
        try {
            val photoFile = File(filesDir, "profile_photo.jpg")
            val fos = FileOutputStream(photoFile)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            fos.flush()
            fos.close()
        } catch (e: Exception) {
            Toast.makeText(this, "Failed to save photo: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveDisplayName(name: String) {
        getSharedPreferences("UserProfile", Context.MODE_PRIVATE)
            .edit()
            .putString("display_name", name)
            .apply()
    }

    private fun showSettingsDialog() {
        val sharedPrefs = getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
        val currentKkm = sharedPrefs.getInt("PREF_KKM", 75)
        val currentPaidFrom = sharedPrefs.getString("PREF_PAID_FROM", "") ?: ""

        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(64, 32, 64, 16)
        }
        val etKkmValue = EditText(this).apply {
            hint = "Target KKM (0-100)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(currentKkm.toString())
        }
        val etPaidFrom = EditText(this).apply {
            hint = "Custom 'Paid From' (comma separated)"
            setText(currentPaidFrom)
        }
        layout.addView(android.widget.TextView(this).apply { text = "Minimum Passing Grade (KKM)"; setTypeface(null, android.graphics.Typeface.BOLD) })
        layout.addView(etKkmValue)
        layout.addView(android.widget.TextView(this).apply { text = "Custom 'Paid From' Names"; setTypeface(null, android.graphics.Typeface.BOLD); setPadding(0, 32, 0, 0) })
        layout.addView(etPaidFrom)

        AlertDialog.Builder(this)
            .setTitle("Settings")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val newKkmStr = etKkmValue.text.toString()
                val newPaidFromStr = etPaidFrom.text.toString()

                val edit = sharedPrefs.edit()
                if (newKkmStr.isNotEmpty()) {
                    val newKkm = newKkmStr.toIntOrNull() ?: 75
                    edit.putInt("PREF_KKM", newKkm)
                }
                edit.putString("PREF_PAID_FROM", newPaidFromStr)
                edit.apply()

                Toast.makeText(this, "Settings saved successfully!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showLogoutDialog() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Logout") { _, _ ->
                firebaseManager.logout()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    bitmap: Bitmap?,
    displayName: String,
    email: String,
    onBackClick: () -> Unit,
    onProfilePhotoClick: () -> Unit,
    onSaveNameClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(id = R.color.bg_main))
    ) {
        Image(
            painter = painterResource(id = R.drawable.wallpaper_studysnap),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.06f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            CenterAlignedTopAppBar(
                title = { 
                    Text(
                        "Profile", 
                        color = colorResource(id = R.color.text_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp 
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = safeSystemPainterResource(android.R.drawable.ic_menu_revert),
                            contentDescription = "Back",
                            tint = colorResource(id = R.color.text_title)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 40.dp)
            ) {
                // Profile Header Card
                Card(
                    shape = RoundedCornerShape(28.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color(0xFF4F46E5), Color(0xFF6366F1), Color(0xFF818CF8))
                                )
                            )
                    ) {
                        // Decorative circles
                        Box(
                            modifier = Modifier
                                .size(180.dp)
                                .align(Alignment.TopEnd)
                                .offset(x = 60.dp, y = (-60).dp)
                                .alpha(0.12f)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .align(Alignment.BottomStart)
                                .offset(x = (-30).dp, y = 30.dp)
                                .alpha(0.08f)
                                .clip(CircleShape)
                                .background(Color.White)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp)
                                .padding(top = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .clickable { onProfilePhotoClick() }
                            ) {
                                Card(
                                    shape = CircleShape,
                                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    border = androidx.compose.foundation.BorderStroke(3.dp, Color.White)
                                ) {
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Profile Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = R.drawable.user_profile),
                                            contentDescription = "Profile Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .align(Alignment.BottomEnd)
                                        .offset(x = (-4).dp)
                                        .shadow(elevation = 6.dp, shape = CircleShape)
                                        .background(Color.White, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_camera_overlay), // Assume this exists from XML
                                        contentDescription = "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Text(
                                text = displayName,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                            Text(
                                text = email,
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // Edit Name Card
                var isEditingName by remember { mutableStateOf(false) }
                var editedName by remember { mutableStateOf(displayName) }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(id = R.color.bg_surface))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Display Name",
                            color = colorResource(id = R.color.text_caption),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.08.sp
                        )

                        if (!isEditingName) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = displayName,
                                    color = colorResource(id = R.color.text_title),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        editedName = displayName
                                        isEditingName = true
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_edit_pen), // Assume it exists
                                        contentDescription = "Edit Name",
                                        tint = colorResource(id = R.color.text_title)
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editedName,
                                    onValueChange = { editedName = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { isEditingName = false }) {
                                        Text("Cancel", color = colorResource(id = R.color.text_caption))
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            onSaveNameClick(editedName)
                                            isEditingName = false
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(id = R.color.brand_primary))
                                    ) {
                                        Text("Save", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Settings Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(id = R.color.bg_surface))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Settings",
                            color = colorResource(id = R.color.text_caption),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.08.sp
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSettingsClick() }
                                .padding(vertical = 12.dp, horizontal = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Color(0xFFEEF2FF), CircleShape), // Equivalent roughly to circle_bg_indigo
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = safeSystemPainterResource(android.R.drawable.ic_menu_preferences),
                                    contentDescription = "Settings",
                                    tint = colorResource(id = R.color.brand_primary),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 16.dp)
                            ) {
                                Text(
                                    text = "App Settings",
                                    color = colorResource(id = R.color.text_title),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "KKM value, payment source",
                                    color = colorResource(id = R.color.text_caption),
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Icon(
                                painter = safeSystemPainterResource(android.R.drawable.ic_media_next),
                                contentDescription = "Arrow",
                                tint = colorResource(id = R.color.text_caption),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Logout Button Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 16.dp)
                        .clickable { onLogoutClick() },
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(id = R.color.bg_surface))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFFFFE4E6), CircleShape), // circle_bg_rose
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = safeSystemPainterResource(android.R.drawable.ic_menu_revert), // Usually Logout arrow
                                contentDescription = "Logout",
                                tint = Color(0xFFE11D48),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Logout",
                            color = Color(0xFFE11D48),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp)
                        )
                        Icon(
                            painter = safeSystemPainterResource(android.R.drawable.ic_media_next),
                            contentDescription = "Arrow",
                            tint = Color(0xFFE11D48).copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = "StudySnap v1.0",
                    color = colorResource(id = R.color.text_caption).copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 32.dp)
                )
            }
        }
    }
}
