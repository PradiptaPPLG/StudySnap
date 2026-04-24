package com.example.studysnap

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter

@Composable
fun safeSystemPainterResource(id: Int): Painter {
    val vector = when (id) {
        android.R.drawable.ic_input_add -> Icons.Default.Add
        android.R.drawable.ic_menu_revert -> Icons.Default.ArrowBack
        android.R.drawable.ic_menu_delete -> Icons.Default.Delete
        android.R.drawable.ic_menu_my_calendar -> Icons.Default.DateRange
        android.R.drawable.ic_menu_camera -> Icons.Default.Add
        android.R.drawable.ic_menu_gallery -> Icons.Default.Info
        android.R.drawable.ic_menu_close_clear_cancel -> Icons.Default.Close
        android.R.drawable.ic_media_play -> Icons.Default.PlayArrow
        android.R.drawable.ic_media_pause -> Icons.Default.Close
        android.R.drawable.ic_media_next -> Icons.Default.ArrowForward
        android.R.drawable.ic_menu_preferences -> Icons.Default.Settings
        android.R.drawable.ic_menu_search -> Icons.Default.Search
        android.R.drawable.ic_dialog_email -> Icons.Default.Email
        android.R.drawable.ic_lock_idle_lock -> Icons.Default.Lock
        android.R.drawable.ic_menu_send -> Icons.Default.Send
        android.R.drawable.ic_menu_manage -> Icons.Default.Settings
        android.R.drawable.ic_menu_more -> Icons.Default.MoreVert
        android.R.drawable.arrow_up_float -> Icons.Default.KeyboardArrowUp
        android.R.drawable.arrow_down_float -> Icons.Default.KeyboardArrowDown
        else -> Icons.Default.Info
    }
    return rememberVectorPainter(vector)
}
