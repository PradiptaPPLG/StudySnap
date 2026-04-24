package com.example.studysnap

import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentContainerView
import com.example.studysnap.moneysnap.AddExpenseActivity
import com.example.studysnap.moneysnap.MoneyFragment

class MainActivity : AppCompatActivity() {

    private lateinit var firebaseManager: FirebaseManager
    private var currentMode = "study"

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(this, "Notification permission is needed for reminders and timer.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        firebaseManager = FirebaseManager()

        if (firebaseManager.currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        val prefs = getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
        currentMode = prefs.getString("app_mode", "study") ?: "study"

        askNotificationPermission()

        setContent {
            var mode by remember { mutableStateOf(currentMode) }

            LaunchedEffect(mode) {
                switchMode(mode)
            }

            MainScreen(
                currentMode = mode,
                onSwitchModeClick = {
                    mode = if (mode == "study") "money" else "study"
                },
                onMainActionClick = {
                    if (mode == "study") {
                        startActivity(Intent(this@MainActivity, SubjectsActivity::class.java))
                    } else {
                        startActivity(Intent(this@MainActivity, AddExpenseActivity::class.java))
                    }
                }
            )
        }
    }

    private fun switchMode(mode: String) {
        currentMode = mode
        getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
            .edit().putString("app_mode", mode).apply()

        // Safety check: ensure fragmentContainer exists in the view hierarchy
        val container = findViewById<View>(R.id.fragmentContainer)
        if (container != null) {
            val fragment = if (mode == "money") MoneyFragment() else StudyFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commitAllowingStateLoss()
        }
    }

    fun showProfileMenu(view: View) {
        val popup = PopupMenu(this, view)
        popup.menu.add("Settings")
        popup.menu.add("Logout")

        popup.setOnMenuItemClickListener { item ->
            when (item.title) {
                "Settings" -> showSettingsDialog()
                "Logout" -> showLogoutDialog()
            }
            true
        }
        popup.show()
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
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

@Composable
fun MainScreen(
    currentMode: String,
    onSwitchModeClick: () -> Unit,
    onMainActionClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        AndroidView(
            factory = { context ->
                FragmentContainerView(context).apply {
                    id = R.id.fragmentContainer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onSwitchModeClick,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (currentMode == "study") 
                        Color(0xFF10B981) 
                    else 
                        Color(0xFFE11D48)
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text(
                    text = if (currentMode == "study") "💸 Money Mode" else "📚 Student Mode",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = onMainActionClick,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (currentMode == "study") 
                         Color(0xFF6366F1) 
                    else 
                         Color(0xFFF59E0B)
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Icon(
                    painter = painterResource(id = if (currentMode == "study") android.R.drawable.ic_menu_search else android.R.drawable.ic_input_add),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp).padding(end = 4.dp)
                )
                Text(
                    text = if (currentMode == "study") "Explore Subjects" else "Add Expense",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}