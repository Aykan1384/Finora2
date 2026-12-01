package com.finora.app

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val Navy = Color(0xFF07182D)
private val Navy2 = Color(0xFF102B43)
private val Green = Color(0xFF62E6A7)
private val Pale = Color(0xFFF3F7F8)
private val Ink = Color(0xFF14283A)
private val Red = Color(0xFFE47770)

data class Tx(val id: Long, val title: String, val amount: Long, val income: Boolean, val category: String, val date: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinoraApp(this) }
    }
}

private fun money(n: Long): String {
    val symbols = DecimalFormatSymbols(Locale("fa", "IR"))
    return DecimalFormat("#,###", symbols).format(n) + " تومان"
}

private fun loadTx(context: Context): MutableList<Tx> {
    val raw = context.getSharedPreferences("finora", Context.MODE_PRIVATE).getString("tx", "[]") ?: "[]"
    val arr = JSONArray(raw)
    return MutableList(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        Tx(o.getLong("id"), o.getString("title"), o.getLong("amount"), o.getBoolean("income"), o.getString("category"), o.getString("date"))
    }
}
private fun saveTx(context: Context, list: List<Tx>) {
    val arr = JSONArray()
    list.forEach { t ->
        arr.put(JSONObject().put("id", t.id).put("title", t.title).put("amount", t.amount)
            .put("income", t.income).put("category", t.category).put("date", t.date))
    }
    context.getSharedPreferences("finora", Context.MODE_PRIVATE).edit().putString("tx", arr.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinoraApp(context: Context) {
    var transactions by remember { mutableStateOf(loadTx(context).toList()) }
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var budget by remember { mutableStateOf(context.getSharedPreferences("finora", 0).getLong("budget", 5000000L).toString()) }
    var goal by remember { mutableStateOf(context.getSharedPreferences("finora", 0).getLong("goal", 20000000L).toString()) }
    var saved by remember { mutableStateOf(context.getSharedPreferences("finora", 0).getLong("saved", 0L).toString()) }

    val income = transactions.filter { it.income }.sumOf { it.amount }
    val expense = transactions.filter { !it.income }.sumOf { it.amount }
    val balance = income - expense
    val currentBudget = budget.toLongOrNull() ?: 0L
    val currentGoal = goal.toLongOrNull() ?: 0L
    val currentSaved = saved.toLongOrNull() ?: 0L

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Green, background = Navy, surface = Navy2, onPrimary = Navy,
        onBackground = Color.White, onSurface = Color.White, secondary = Green
    )) {
        Scaffold(
            containerColor = Pale,
            topBar = {
                TopAppBar(
                    title = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).background(Green, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AccountBalanceWallet, null, tint = Navy)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Finora", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    }},
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Navy) {
                    val labels = listOf("خانه", "تراکنش‌ها", "بودجه", "گزارش")
                    val icons = listOf(Icons.Default.Home, Icons.Default.ReceiptLong, Icons.Default.Savings, Icons.Default.BarChart)
                    labels.forEachIndexed { i, label ->
                        NavigationBarItem(selected = tab == i, onClick = { tab = i },
                            icon = { Icon(icons[i], null) }, label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Green, selectedTextColor = Green,
                                unselectedIconColor = Color.LightGray, unselectedTextColor = Color.LightGray,
                                indicatorColor = Navy2))
                    }
                }
            },
            floatingActionButton = {
                if (tab == 0 || tab == 1) FloatingActionButton(
                    onClick = { showAdd = true }, containerColor = Green, contentColor = Navy
                ) { Icon(Icons.Default.Add, "افزودن تراکنش") }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(Modifier.padding(padding), balance, income, expense, transactions) { tab = 1 }
                1 -> TransactionsScreen(Modifier.padding(padding), transactions,
                    onDelete = { tx -> transactions = transactions.filterNot { it.id == tx.id }; saveTx(context, transactions) })
                2 -> BudgetScreen(Modifier.padding(padding), budget, { budget = it; context.getSharedPreferences("finora",0).edit().putLong("budget", it.toLongOrNull() ?: 0L).apply() },
                    goal, { goal = it; context.getSharedPreferences("finora",0).edit().putLong("goal", it.toLongOrNull() ?: 0L).apply() },
                    saved, { saved = it; context.getSharedPreferences("finora",0).edit().putLong("saved", it.toLongOrNull() ?: 0L).apply() }, expense)
                3 -> ReportsScreen(Modifier.padding(padding), income, expense, transactions.size)
            }
        }
        if (showAdd) AddTransactionDialog(
            onDismiss = { showAdd = false },
            onSave = { title, amount, isIncome, category ->
                val tx = Tx(System.currentTimeMillis(), title, amount, isIncome, category, "امروز")
                transactions = listOf(tx) + transactions
                saveTx(context, transactions)
                showAdd = false
            }
        )
    }
}

@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().background(Pale).padding(16.dp), content = content)
}
@Composable
private fun HomeScreen(modifier: Modifier, balance: Long, income: Long, expense: Long, tx: List<Tx>, onAll: () -> Unit) {
    Page(modifier) {
        Text("سلام! 👋", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("خلاصه وضعیت مالی شما", color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(22.dp)).padding(20.dp)) {
            Text("موجودی خالص ثبت‌شده", color = Color.LightGray)
            Spacer(Modifier.height(8.dp))
            Text(money(balance), color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("درآمد", color = Green); Text(money(income), color = Color.White, fontWeight = FontWeight.SemiBold) }
                Column { Text("هزینه", color = Color(0xFFFFA69E)); Text(money(expense), color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("تراکنش‌های اخیر", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("مشاهده همه", color = Color(0xFF168A68), modifier = Modifier.clickable { onAll() })
        }
        Spacer(Modifier.height(8.dp))
        if (tx.isEmpty()) EmptyState("هنوز تراکنشی ثبت نکرده‌اید")
        else tx.take(5).forEach { TransactionRow(it) }
    }
}
@Composable
private fun TransactionsScreen(modifier: Modifier, tx: List<Tx>, onDelete: (Tx) -> Unit) {
    Page(modifier) {
        Text("همه تراکنش‌ها", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (tx.isEmpty()) EmptyState("برای شروع، دکمه + را بزنید")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tx, key = { it.id }) { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TransactionRow(item) }
                    IconButton(onClick = { onDelete(item) }) { Icon(Icons.Default.DeleteOutline, "حذف", tint = Red) }
                }
            }
        }
    }
}
@Composable
private fun TransactionRow(tx: Tx) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(if (tx.income) Color(0xFFE0F7EC) else Color(0xFFFFE9E6), CircleShape), contentAlignment = Alignment.Center) {
                Icon(if (tx.income) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null, tint = if (tx.income) Color(0xFF168A68) else Red)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tx.title, color = Ink, fontWeight = FontWeight.SemiBold)
                Text("${tx.category} • ${tx.date}", color = Color.Gray, fontSize = 12.sp)
            }
            Text((if (tx.income) "+" else "−") + money(tx.amount), color = if (tx.income) Color(0xFF168A68) else Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
@Composable
private fun BudgetScreen(modifier: Modifier, budget: String, setBudget: (String)->Unit, goal: String, setGoal: (String)->Unit,
                         saved: String, setSaved: (String)->Unit, expense: Long) {
    Page(modifier) {
        Text("بودجه و پس‌انداز", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp)) {
                Text("بودجه ماهانه", color = Ink, fontWeight = FontWeight.Bold)
                Text("سقف هزینه‌ای که برای ماه در نظر گرفته‌اید", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = budget, onValueChange = setBudget, label = { Text("بودجه به تومان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                val max = budget.toLongOrNull() ?: 0L
                val progress = if (max > 0) (expense.toFloat()/max).coerceIn(0f,1f) else 0f
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = if (expense > max && max > 0) Red else Green)
                Text("هزینه ثبت‌شده: ${money(expense)} از ${money(max)}", color = Color.Gray, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp)) {
                Text("هدف پس‌انداز", color = Ink, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = goal, onValueChange = setGoal, label = { Text("مبلغ هدف به تومان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = saved, onValueChange = setSaved, label = { Text("مبلغ پس‌اندازشده به تومان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                val g = goal.toLongOrNull() ?: 0L
                val s = saved.toLongOrNull() ?: 0L
                val p = if (g > 0) (s.toFloat()/g).coerceIn(0f,1f) else 0f
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(), color = Green)
                Text("${(p*100).toInt()}٪ تکمیل شده • ${money((g-s).coerceAtLeast(0))} باقی‌مانده", color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}
@Composable
private fun ReportsScreen(modifier: Modifier, income: Long, expense: Long, count: Int) {
    Page(modifier) {
        Text("گزارش مالی", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        SummaryCard("مجموع درآمد ثبت‌شده", money(income), Green)
        SummaryCard("مجموع هزینه ثبت‌شده", money(expense), Red)
        SummaryCard("خالص جریان مالی", money(income-expense), Navy2)
        SummaryCard("تعداد تراکنش‌ها", count.toString(), Color(0xFF2787B8))
        Text("این گزارش بر اساس تمام تراکنش‌های ذخیره‌شده در دستگاه محاسبه می‌شود.", color = Color.Gray, fontSize = 12.sp)
    }
}
@Composable
private fun SummaryCard(label: String, value: String, accent: Color) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(42.dp).background(accent, RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(12.dp))
            Column { Text(label, color = Color.Gray); Text(value, color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        }
    }
}
@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
        Text(message, color = Color.Gray)
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTransactionDialog(onDismiss: () -> Unit, onSave: (String, Long, Boolean, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var income by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("عمومی") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت تراکنش", color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !income, onClick = { income = false }, label = { Text("هزینه") })
                    FilterChip(selected = income, onClick = { income = true }, label = { Text("درآمد") })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان تراکنش") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit) }, label = { Text("مبلغ به تومان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("دسته‌بندی") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = amount.toLongOrNull()
                if (title.isNotBlank() && value != null && value > 0) onSave(title.trim(), value, income, category.ifBlank { "عمومی" })
            }) { Text("ذخیره", color = Color(0xFF168A68)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
        containerColor = Color.White
    )
}
