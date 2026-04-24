package com.example.studysnap.moneysnap

import com.example.studysnap.safeSystemPainterResource

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.studysnap.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ShoppingNotesActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            val calendar = remember { Calendar.getInstance() }
            val displayFormat = remember { SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.ENGLISH) }

            var items by remember { mutableStateOf<List<ShoppingItem>>(emptyList()) }
            var checkedTotal by remember { mutableStateOf(0L) }
            var allTotal by remember { mutableStateOf(0L) }
            var dateLabel by remember { mutableStateOf(getDateLabel(calendar, displayFormat)) }
            var isFormExpanded by remember { mutableStateOf(true) }
            var refreshTrigger by remember { mutableStateOf(0) }

            // Form fields
            var formCategory by remember { mutableStateOf("") }
            var formItemName by remember { mutableStateOf("") }
            var formPrice by remember { mutableStateOf("") }

            val loadData = {
                val date = getStartOfDay(calendar.timeInMillis)
                lifecycleScope.launch(Dispatchers.IO) {
                    val dao = AppDatabase.getInstance(context).shoppingItemDao()
                    val result = dao.getByDate(date)
                    val ct = dao.getCheckedTotal(date)
                    val at = dao.getAllTotal(date)
                    withContext(Dispatchers.Main) {
                        items = result
                        checkedTotal = ct
                        allTotal = at
                    }
                }
                Unit
            }

            LaunchedEffect(refreshTrigger) { loadData() }

            val allChecked = items.isNotEmpty() && items.all { it.isChecked }
            val hasUnaddedChecked = items.any { it.isChecked && !it.isAddedToExpense }

            ShoppingNotesScreen(
                dateLabel = dateLabel,
                items = items,
                checkedTotal = checkedTotal,
                allTotal = allTotal,
                isFormExpanded = isFormExpanded,
                formCategory = formCategory,
                formItemName = formItemName,
                formPrice = formPrice,
                allChecked = allChecked,
                hasUnaddedChecked = hasUnaddedChecked,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onDateClick = {
                    val datePicker = com.google.android.material.datepicker.MaterialDatePicker.Builder.datePicker()
                        .setTitleText("Select date")
                        .setSelection(calendar.timeInMillis + calendar.timeZone.getOffset(calendar.timeInMillis))
                        .build()
                    datePicker.addOnPositiveButtonClickListener { selectionMillis ->
                        val localCal = Calendar.getInstance()
                        localCal.timeInMillis = selectionMillis
                        calendar.set(Calendar.YEAR, localCal.get(Calendar.YEAR))
                        calendar.set(Calendar.MONTH, localCal.get(Calendar.MONTH))
                        calendar.set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
                        dateLabel = getDateLabel(calendar, displayFormat)
                        refreshTrigger++
                    }
                    datePicker.show(supportFragmentManager, "SHOPPING_DATE_PICKER")
                },
                onToggleForm = { isFormExpanded = !isFormExpanded },
                onFormCategoryChange = { formCategory = it },
                onFormItemNameChange = { formItemName = it },
                onFormPriceChange = { formPrice = it },
                onAddItem = {
                    val name = formItemName.trim()
                    val priceVal = formPrice.trim().toLongOrNull()
                    if (name.isEmpty()) {
                        Toast.makeText(context, "Item name required", Toast.LENGTH_SHORT).show()
                    } else if (priceVal == null || priceVal <= 0) {
                        Toast.makeText(context, "Enter valid price", Toast.LENGTH_SHORT).show()
                    } else {
                        val item = ShoppingItem(
                            date = getStartOfDay(calendar.timeInMillis),
                            category = formCategory.trim().ifEmpty { null },
                            name = name,
                            price = priceVal
                        )
                        lifecycleScope.launch(Dispatchers.IO) {
                            AppDatabase.getInstance(context).shoppingItemDao().insert(item)
                            withContext(Dispatchers.Main) {
                                formCategory = ""; formItemName = ""; formPrice = ""
                                refreshTrigger++
                            }
                        }
                    }
                },
                onItemCheckedChange = { item, isChecked ->
                    lifecycleScope.launch(Dispatchers.IO) {
                        AppDatabase.getInstance(context).shoppingItemDao().updateChecked(item.id, isChecked)
                        withContext(Dispatchers.Main) { refreshTrigger++ }
                    }
                },
                onDeleteItem = { item ->
                    lifecycleScope.launch(Dispatchers.IO) {
                        AppDatabase.getInstance(context).shoppingItemDao().deleteById(item.id)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "\"${item.name}\" deleted", Toast.LENGTH_SHORT).show()
                            refreshTrigger++
                        }
                    }
                },
                onCheckAll = {
                    val newState = !allChecked
                    lifecycleScope.launch(Dispatchers.IO) {
                        AppDatabase.getInstance(context).shoppingItemDao().updateAllChecked(getStartOfDay(calendar.timeInMillis), newState)
                        withContext(Dispatchers.Main) { refreshTrigger++ }
                    }
                },
                onAddToExpenses = {
                    val date = getStartOfDay(calendar.timeInMillis)
                    lifecycleScope.launch(Dispatchers.IO) {
                        val dao = AppDatabase.getInstance(context).shoppingItemDao()
                        val unaddedItems = dao.getCheckedUnadded(date)
                        if (unaddedItems.isEmpty()) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "No items selected", Toast.LENGTH_SHORT).show()
                            }
                            return@launch
                        }
                        withContext(Dispatchers.Main) {
                            MaterialAlertDialogBuilder(this@ShoppingNotesActivity)
                                .setTitle("Confirm")
                                .setMessage("Are you sure? Changes cannot be undone.")
                                .setPositiveButton("Yes") { _, _ ->
                                    performAddToExpenses(date, unaddedItems) { refreshTrigger++ }
                                }
                                .setNegativeButton("Cancel", null)
                                .show()
                        }
                    }
                }
            )
        }
    }

    private fun performAddToExpenses(date: Long, items: List<ShoppingItem>, onDone: () -> Unit) {
        lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getInstance(this@ShoppingNotesActivity)
            val expenseDao = db.expenseDao()
            val shoppingDao = db.shoppingItemDao()

            db.runInTransaction {
                for (item in items) {
                    val categoryName = when (item.category?.uppercase()) {
                        "FOOD" -> Category.FOOD.name
                        "TRANSPORT" -> Category.TRANSPORT.name
                        "GROCERIES" -> Category.GROCERIES.name
                        "UTILITIES" -> Category.UTILITIES.name
                        "HEALTH" -> Category.HEALTH.name
                        "ENTERTAINMENT" -> Category.ENTERTAINMENT.name
                        "SHOPPING" -> Category.SHOPPING.name
                        "EDUCATION" -> Category.EDUCATION.name
                        else -> Category.SHOPPING.name
                    }
                    val expense = Expense(
                        amount = item.price.toInt(),
                        itemName = item.name,
                        category = categoryName,
                        paymentMethod = "Cash",
                        paidFrom = "Me",
                        type = "expense",
                        date = item.date
                    )
                    expenseDao.insert(expense)
                    shoppingDao.updateAddedToExpense(item.id, true)
                }
            }

            withContext(Dispatchers.Main) {
                Toast.makeText(this@ShoppingNotesActivity, "✅ Added to expenses!", Toast.LENGTH_SHORT).show()
                onDone()
            }
        }
    }

    private fun getStartOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getDateLabel(calendar: Calendar, displayFormat: SimpleDateFormat): String {
        val todayCal = Calendar.getInstance()
        return if (calendar.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
            calendar.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)) {
            "Today, ${SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH).format(calendar.time)}"
        } else {
            displayFormat.format(calendar.time)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingNotesScreen(
    dateLabel: String,
    items: List<ShoppingItem>,
    checkedTotal: Long,
    allTotal: Long,
    isFormExpanded: Boolean,
    formCategory: String,
    formItemName: String,
    formPrice: String,
    allChecked: Boolean,
    hasUnaddedChecked: Boolean,
    onBackClick: () -> Unit,
    onDateClick: () -> Unit,
    onToggleForm: () -> Unit,
    onFormCategoryChange: (String) -> Unit,
    onFormItemNameChange: (String) -> Unit,
    onFormPriceChange: (String) -> Unit,
    onAddItem: () -> Unit,
    onItemCheckedChange: (ShoppingItem, Boolean) -> Unit,
    onDeleteItem: (ShoppingItem) -> Unit,
    onCheckAll: () -> Unit,
    onAddToExpenses: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shopping Notes", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_revert), contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp)
        ) {
            // Date Selector
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    onClick = onDateClick
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Shopping Date", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text(dateLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_my_calendar), contentDescription = "Pick Date", tint = Color(0xFF818CF8))
                    }
                }
            }

            // Add Item Form
            item {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onToggleForm() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Add Item", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                            Icon(
                                painterResource(id = if (isFormExpanded) android.R.drawable.arrow_up_float else android.R.drawable.arrow_down_float),
                                contentDescription = "Toggle",
                                tint = Color(0xFF94A3B8)
                            )
                        }

                        AnimatedVisibility(visible = isFormExpanded) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                OutlinedTextField(
                                    value = formCategory,
                                    onValueChange = onFormCategoryChange,
                                    label = { Text("Category (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                )
                                OutlinedTextField(
                                    value = formItemName,
                                    onValueChange = onFormItemNameChange,
                                    label = { Text("Item Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                )
                                OutlinedTextField(
                                    value = formPrice,
                                    onValueChange = onFormPriceChange,
                                    label = { Text("Price (Rp)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                )
                                Button(
                                    onClick = onAddItem,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                                ) {
                                    Text("Add to List")
                                }
                            }
                        }
                    }
                }
            }

            // Summary + Actions
            if (items.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Checked", color = Color(0xFF94A3B8), fontSize = 12.sp)
                                    Text(CurrencyHelper.formatRupiah(checkedTotal), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF10B981))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("All Items", color = Color(0xFF94A3B8), fontSize = 12.sp)
                                    Text(CurrencyHelper.formatRupiah(allTotal), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF1E293B))
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onCheckAll,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (allChecked) "Uncheck All" else "Check All", fontSize = 13.sp)
                                }
                                Button(
                                    onClick = onAddToExpenses,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                                    enabled = hasUnaddedChecked
                                ) {
                                    Text(if (hasUnaddedChecked) "Add to Expenses" else "Added", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Items List Header
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Items", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (items.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🛒", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No items yet", color = Color(0xFF94A3B8), fontSize = 16.sp)
                        }
                    }
                }
            } else {
                items(items, key = { it.id }) { item ->
                    ShoppingItemCard(
                        item = item,
                        onCheckedChange = { isChecked -> onItemCheckedChange(item, isChecked) },
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
fun ShoppingItemCard(
    item: ShoppingItem,
    onCheckedChange: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Item") },
            text = { Text("Delete \"${item.name}\"?") },
            confirmButton = {
                TextButton(onClick = { onDelete(); showDeleteConfirm = false }) { Text("Delete", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onCheckedChange(!item.isChecked) },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox icon
            IconButton(
                onClick = { onCheckedChange(!item.isChecked) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painterResource(
                        id = if (item.isChecked) R.drawable.ic_check_circle else R.drawable.ic_radio_button_unchecked
                    ),
                    contentDescription = if (item.isChecked) "Checked" else "Unchecked",
                    tint = if (item.isChecked) Color(0xFF10B981) else Color(0xFFCBD5E1)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (item.isChecked) Color(0xFF94A3B8) else Color(0xFF1E293B),
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.alpha(if (item.isChecked) 0.5f else 1f)
                )
                if (!item.category.isNullOrBlank()) {
                    Text(
                        text = item.category,
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.alpha(if (item.isChecked) 0.5f else 1f)
                    )
                }
            }

            Text(
                text = CurrencyHelper.formatRupiah(item.price),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (item.isChecked) Color(0xFF94A3B8) else Color(0xFF1E293B),
                modifier = Modifier.alpha(if (item.isChecked) 0.5f else 1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(20.dp)) {
                Icon(
                    safeSystemPainterResource(android.R.drawable.ic_menu_delete),
                    contentDescription = "Delete",
                    tint = Color(0xFFB00020),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
