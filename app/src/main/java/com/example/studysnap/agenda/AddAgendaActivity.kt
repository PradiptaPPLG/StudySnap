package com.example.studysnap.agenda

import com.example.studysnap.safeSystemPainterResource

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.studysnap.moneysnap.AppDatabase
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume

class AddAgendaActivity : ComponentActivity() {

    private var selectedDateMillis: Long = 0L

    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedDateMillis = intent.getLongExtra("SELECTED_DATE_MILLIS", System.currentTimeMillis())

        setContent {
            val context = LocalContext.current
            var title by remember { mutableStateOf("") }
            var description by remember { mutableStateOf("") }

            val cal = remember { Calendar.getInstance() }
            var startHour by remember { mutableStateOf(cal.get(Calendar.HOUR_OF_DAY)) }
            var startMinute by remember { mutableStateOf(cal.get(Calendar.MINUTE)) }
            var endHour by remember { mutableStateOf((cal.get(Calendar.HOUR_OF_DAY) + 1).coerceAtMost(23)) }
            var endMinute by remember { mutableStateOf(cal.get(Calendar.MINUTE)) }

            var latitude by remember { mutableStateOf<Double?>(null) }
            var longitude by remember { mutableStateOf<Double?>(null) }
            var locationText by remember { mutableStateOf("Location not selected") }
            var isLocationLoading by remember { mutableStateOf(false) }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
                val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                if (fineGranted || coarseGranted) {
                    isLocationLoading = true
                    fetchLocation { lat, lng, address ->
                        latitude = lat
                        longitude = lng
                        locationText = address ?: "Location not selected"
                        isLocationLoading = false
                    }
                } else {
                    Toast.makeText(context, "Location permission is required", Toast.LENGTH_SHORT).show()
                }
            }

            AddAgendaScreen(
                title = title,
                description = description,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute,
                locationText = locationText,
                isLocationLoading = isLocationLoading,
                onTitleChange = { title = it },
                onDescChange = { description = it },
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onStartTimePick = {
                    TimePickerDialog(context, { _, h, m ->
                        startHour = h
                        startMinute = m
                        if (startHour > endHour || (startHour == endHour && startMinute >= endMinute)) {
                            endHour = (startHour + 1).coerceAtMost(23)
                            endMinute = startMinute
                            if (endHour == 23 && startHour == 23) endMinute = 59
                        }
                    }, startHour, startMinute, true).show()
                },
                onEndTimePick = {
                    TimePickerDialog(context, { _, h, m ->
                        endHour = h
                        endMinute = m
                    }, endHour, endMinute, true).show()
                },
                onCheckLocation = {
                    val locManager = getSystemService(LOCATION_SERVICE) as LocationManager
                    val gpsEnabled = locManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                            locManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

                    if (!gpsEnabled) {
                        Toast.makeText(context, "Please enable GPS first", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        return@AddAgendaScreen
                    }

                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

                    if (hasPerm) {
                        isLocationLoading = true
                        fetchLocation { lat, lng, address ->
                            latitude = lat
                            longitude = lng
                            locationText = address ?: "Location not selected"
                            isLocationLoading = false
                        }
                    } else {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    }
                },
                onSave = {
                    if (title.trim().isEmpty()) {
                        Toast.makeText(context, "Title is required", Toast.LENGTH_SHORT).show()
                        return@AddAgendaScreen
                    }

                    val exactStartMillis = getExactMillis(selectedDateMillis, startHour, startMinute)
                    val exactEndMillis = getExactMillis(selectedDateMillis, endHour, endMinute)

                    if (exactEndMillis <= exactStartMillis) {
                        Toast.makeText(context, "End time must be after start time", Toast.LENGTH_SHORT).show()
                        return@AddAgendaScreen
                    }

                    val dateNormalized = selectedDateMillis

                    lifecycleScope.launch(Dispatchers.IO) {
                        val db = AppDatabase.getInstance(this@AddAgendaActivity)
                        val overlap = db.agendaDao().getOverlapping(dateNormalized, exactStartMillis, exactEndMillis)

                        if (overlap != null) {
                            withContext(Dispatchers.Main) {
                                androidx.appcompat.app.AlertDialog.Builder(this@AddAgendaActivity)
                                    .setTitle("Time Conflict")
                                    .setMessage("This agenda overlaps with: ${overlap.title}. Do you still want to save it?")
                                    .setPositiveButton("Save Anyway") { _, _ ->
                                        saveToDatabase(title.trim(), description.trim(), dateNormalized, exactStartMillis, exactEndMillis, latitude, longitude)
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            }
                        } else {
                            saveToDatabase(title.trim(), description.trim(), dateNormalized, exactStartMillis, exactEndMillis, latitude, longitude)
                        }
                    }
                }
            )
        }
    }

    private fun getExactMillis(dateMillis: Long, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dateMillis
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun fetchLocation(onResult: (Double?, Double?, String?) -> Unit) {
        lifecycleScope.launch {
            try {
                val location = withTimeout(10_000L) {
                    getCurrentLocationSuspend()
                } ?: getLastKnownLocationSuspend()

                if (location != null) {
                    val lat = location.first
                    val lng = location.second
                    val address = withContext(Dispatchers.IO) {
                        try {
                            @Suppress("DEPRECATION")
                            val results = Geocoder(this@AddAgendaActivity, Locale.getDefault())
                                .getFromLocation(lat, lng, 1)
                            results?.firstOrNull()?.let { addr ->
                                val parts = mutableListOf<String>()
                                addr.locality?.let { parts.add(it) }
                                addr.adminArea?.let { parts.add(it) }
                                addr.countryName?.let { parts.add(it) }
                                if (parts.isNotEmpty()) parts.joinToString(", ") else null
                            }
                        } catch (_: Exception) { null }
                    }
                    val coordText = String.format(Locale.ENGLISH, "%.6f, %.6f", lat, lng)
                    val displayText = if (address != null) "$address\n($coordText)" else "Lat: ${String.format(Locale.ENGLISH, "%.6f", lat)}, Lng: ${String.format(Locale.ENGLISH, "%.6f", lng)}"
                    onResult(lat, lng, displayText)
                } else {
                    Toast.makeText(this@AddAgendaActivity, "Unable to get location", Toast.LENGTH_SHORT).show()
                    onResult(null, null, null)
                }
            } catch (e: Exception) {
                Toast.makeText(this@AddAgendaActivity, "Unable to get location", Toast.LENGTH_SHORT).show()
                onResult(null, null, null)
            }
        }
    }

    @Suppress("MissingPermission")
    private suspend fun getCurrentLocationSuspend(): Pair<Double, Double>? {
        return suspendCancellableCoroutine { continuation ->
            val cancellationTokenSource = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellationTokenSource.cancel() }
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellationTokenSource.token)
                .addOnSuccessListener { location ->
                    if (location != null) continuation.resume(Pair(location.latitude, location.longitude))
                    else continuation.resume(null)
                }
                .addOnFailureListener { continuation.resume(null) }
        }
    }

    @Suppress("MissingPermission")
    private suspend fun getLastKnownLocationSuspend(): Pair<Double, Double>? {
        return suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) continuation.resume(Pair(location.latitude, location.longitude))
                    else continuation.resume(null)
                }
                .addOnFailureListener { continuation.resume(null) }
        }
    }

    private fun saveToDatabase(title: String, desc: String, date: Long, start: Long, end: Long, lat: Double?, lng: Double?) {
        val agenda = Agenda(
            title = title,
            description = desc.ifEmpty { null },
            date = date,
            startTime = start,
            endTime = end,
            createdAt = System.currentTimeMillis(),
            latitude = lat,
            longitude = lng
        )

        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.getInstance(this@AddAgendaActivity).agendaDao().insert(agenda)
            withContext(Dispatchers.Main) {
                Toast.makeText(this@AddAgendaActivity, "Agenda saved!", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAgendaScreen(
    title: String,
    description: String,
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
    locationText: String,
    isLocationLoading: Boolean,
    onTitleChange: (String) -> Unit,
    onDescChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onStartTimePick: () -> Unit,
    onEndTimePick: () -> Unit,
    onCheckLocation: () -> Unit,
    onSave: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Agenda", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_revert), contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Title & Description card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = onTitleChange,
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = onDescChange,
                        label = { Text("Description (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Time card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Time", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Card(
                            onClick = onStartTimePick,
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Start", color = Color(0xFF64748B), fontSize = 12.sp)
                                Text(
                                    String.format(Locale.ENGLISH, "%02d:%02d", startHour, startMinute),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = Color(0xFF3B82F6)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Card(
                            onClick = onEndTimePick,
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("End", color = Color(0xFF64748B), fontSize = 12.sp)
                                Text(
                                    String.format(Locale.ENGLISH, "%02d:%02d", endHour, endMinute),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = Color(0xFFF43F5E)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Location card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Location", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(locationText, color = Color(0xFF64748B), fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onCheckLocation,
                        enabled = !isLocationLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isLocationLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Getting location...")
                        } else {
                            Icon(safeSystemPainterResource(android.R.drawable.ic_menu_compass), contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Get My Location")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save button
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
            ) {
                Text("Save Agenda", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
