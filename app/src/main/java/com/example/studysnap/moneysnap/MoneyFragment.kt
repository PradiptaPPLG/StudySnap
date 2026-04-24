package com.example.studysnap.moneysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.studysnap.MainActivity
import com.example.studysnap.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MoneyFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return ComposeView(requireContext()).apply {
            setContent {
                MoneyScreen()
            }
        }
    }

    @Composable
    fun MoneyScreen() {
        val context = LocalContext.current
        var expenses by remember { mutableStateOf<List<Expense>>(emptyList()) }
        var monthTotal by remember { mutableStateOf(0L) }
        var weekTotal by remember { mutableStateOf(0L) }
        var topCategory by remember { mutableStateOf<String?>(null) }

        val monthLabel = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()) }

        val loadData = {
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(context).expenseDao()
                val allExpenses = dao.getAllDesc()

                val calMonth = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val monthStart = calMonth.timeInMillis
                calMonth.add(Calendar.MONTH, 1)
                val monthEnd = calMonth.timeInMillis

                val calWeek = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_WEEK, firstDayOfWeek); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val weekStart = calWeek.timeInMillis
                calWeek.add(Calendar.WEEK_OF_YEAR, 1)
                val weekEnd = calWeek.timeInMillis

                val mt = dao.getTotalInRange(monthStart, monthEnd)
                val wt = dao.getTotalInRange(weekStart, weekEnd)
                val tc = dao.getTopCategoryInRange(monthStart, monthEnd)

                withContext(Dispatchers.Main) {
                    expenses = allExpenses
                    monthTotal = mt.toLong()
                    weekTotal = wt.toLong()
                    topCategory = tc
                }
            }
            Unit
        }

        LaunchedEffect(Unit) { loadData() }

        // Auto-refresh on resume
        DisposableEffect(viewLifecycleOwner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    loadData()
                }
            }
            viewLifecycleOwner.lifecycle.addObserver(observer)
            onDispose { viewLifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
        ) {
            // Header with settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("MoneySnap", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Color(0xFF1E293B))
                IconButton(onClick = {
                    // Delegate to MainActivity settings menu
                    (activity as? MainActivity)?.let { main ->
                        val menuView = requireView()
                        main.showProfileMenu(menuView)
                    }
                }) {
                    Icon(safeSystemPainterResource(android.R.drawable.ic_menu_manage), contentDescription = "Settings", tint = Color(0xFF64748B))
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                // Dashboard card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(monthLabel, color = Color(0xFF94A3B8), fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                CurrencyHelper.formatRupiah(monthTotal),
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            Spacer(modifier = Modifier.height(16.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("This Week", color = Color(0xFF94A3B8), fontSize = 12.sp)
                                    Text(
                                        CurrencyHelper.formatRupiah(weekTotal),
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val insightText = if (topCategory != null) {
                                        val cat = try { Category.valueOf(topCategory!!) } catch (_: Exception) { Category.OTHER }
                                        "📊 Top: ${cat.displayName()} ${cat.emoji()}"
                                    } else "📊 No data yet"
                                    Text(insightText, color = Color(0xFF818CF8), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                // Shopping Notes Quick Action
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF6366F1)),
                        onClick = { context.startActivity(Intent(context, ShoppingNotesActivity::class.java)) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🛒", fontSize = 24.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Shopping Notes", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Plan your shopping list", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                            }
                            Icon(safeSystemPainterResource(android.R.drawable.ic_menu_send), contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                        }
                    }
                }

                // Recent expenses header
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Expenses", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (expenses.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("💰", fontSize = 48.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No expenses yet", color = Color(0xFF94A3B8), fontSize = 16.sp)
                                Text("Tap + to track your spending", color = Color(0xFFCBD5E1), fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    items(expenses) { expense ->
                        ExpenseItemCard(
                            expense = expense,
                            onLongClick = {
                                showDeleteDialog(expense) { loadData() }
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    private fun showDeleteDialog(expense: Expense, onDone: () -> Unit) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Delete Expense")
            .setMessage("Delete \"${expense.itemName}\" (${CurrencyHelper.formatRupiah(expense.amount)})?")
            .setPositiveButton("Delete") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    AppDatabase.getInstance(requireContext()).expenseDao().deleteById(expense.id)
                    withContext(Dispatchers.Main) { onDone() }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

@Composable
fun ExpenseItemCard(
    expense: Expense,
    onLongClick: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }
    val cat = remember(expense.category) {
        try { Category.valueOf(expense.category) } catch (_: Exception) { Category.OTHER }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = {})
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category emoji badge
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF1F5F9)),
                contentAlignment = Alignment.Center
            ) {
                Text(cat.emoji(), fontSize = 20.sp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(expense.itemName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1E293B))
                Row {
                    Text(cat.displayName(), color = Color(0xFF94A3B8), fontSize = 12.sp)
                    Text(" • ", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Text(expense.paymentMethod, color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    CurrencyHelper.formatRupiah(expense.amount),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFFF43F5E) // Rose for expense
                )
                Text(
                    dateFormat.format(Date(expense.date)),
                    fontSize = 11.sp,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}
