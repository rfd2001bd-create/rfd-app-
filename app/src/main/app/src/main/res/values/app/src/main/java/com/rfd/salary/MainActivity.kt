package com.rfd.salary

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Green = Color(0xFF007A3D)
private val DeepGreen = Color(0xFF005A2B)
private val Pale = Color(0xFFF4F7FC)
private val Ink = Color(0xFF17212B)

data class AttendanceEntry(val date: String, val status: String)
data class OtEntry(val date: String, val hours: Double, val rate: Double)

class RfdStore(context: Context) {
    private val prefs = context.getSharedPreferences("rfd_local_data", Context.MODE_PRIVATE)

    fun attendance(): List<AttendanceEntry> {
        val a = JSONArray(prefs.getString("attendance", "[]"))
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            AttendanceEntry(o.optString("date"), o.optString("status"))
        }
    }
    fun saveAttendance(entry: AttendanceEntry) {
        val list = attendance().filterNot { it.date == entry.date }.toMutableList()
        list.add(entry)
        val a = JSONArray()
        list.sortedBy { it.date }.forEach { a.put(JSONObject().put("date", it.date).put("status", it.status)) }
        prefs.edit().putString("attendance", a.toString()).apply()
    }
    fun overtime(): List<OtEntry> {
        val a = JSONArray(prefs.getString("overtime", "[]"))
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            OtEntry(o.optString("date"), o.optDouble("hours"), o.optDouble("rate"))
        }
    }
    fun saveOvertime(entry: OtEntry) {
        val list = overtime().filterNot { it.date == entry.date }.toMutableList()
        list.add(entry)
        val a = JSONArray()
        list.sortedBy { it.date }.forEach { a.put(JSONObject().put("date", it.date).put("hours", it.hours).put("rate", it.rate)) }
        prefs.edit().putString("overtime", a.toString()).apply()
    }
    fun salary(): Map<String, Double> {
        val o = JSONObject(prefs.getString("salary", "{}"))
        val keys = listOf("মূল বেতন", "চিকেন বিল", "নাইট বিল", "বোনাস", "অন্যান্য আয়", "মোট কর্তন")
        return keys.associateWith { o.optDouble(it, defaultSalary(it)) }
    }
    fun saveSalary(values: Map<String, Double>) {
        val o = JSONObject()
        values.forEach { (k,v) -> o.put(k,v) }
        prefs.edit().putString("salary", o.toString()).apply()
    }
    fun otRate(): Double = prefs.getFloat("ot_rate", 200f).toDouble()
    fun saveOtRate(rate: Double) { prefs.edit().putFloat("ot_rate", rate.toFloat()).apply() }
    fun exportJson(): String {
        val root = JSONObject()
        root.put("app", "R.F.D.")
        root.put("version", 2)
        root.put("attendance", JSONArray(prefs.getString("attendance", "[]")))
        root.put("overtime", JSONArray(prefs.getString("overtime", "[]")))
        root.put("salary", JSONObject(prefs.getString("salary", "{}")))
        root.put("ot_rate", otRate())
        return root.toString(2)
    }
    fun importJson(json: String) {
        val root = JSONObject(json)
        require(root.optString("app") == "R.F.D.") { "এটি R.F.D. ব্যাকআপ ফাইল নয়" }
        require(root.optInt("version", 0) in 1..2) { "ব্যাকআপ ফাইলের সংস্করণ সমর্থিত নয়" }
        val attendance = root.optJSONArray("attendance") ?: JSONArray()
        val overtime = root.optJSONArray("overtime") ?: JSONArray()
        val salary = root.optJSONObject("salary") ?: JSONObject()
        prefs.edit()
            .putString("attendance", attendance.toString())
            .putString("overtime", overtime.toString())
            .putString("salary", salary.toString())
            .putFloat("ot_rate", root.optDouble("ot_rate", 200.0).toFloat())
            .apply()
    }
    fun clearAll() { prefs.edit().clear().apply() }
    private fun defaultSalary(key: String) = when(key) {
        "মূল বেতন" -> 15000.0
        "চিকেন বিল" -> 600.0
        "নাইট বিল" -> 800.0
        "বোনাস" -> 1000.0
        "অন্যান্য আয়" -> 500.0
        else -> 500.0
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = RfdStore(this)
        setContent { RfdApp(store, this) }
    }
}

private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
private fun monthTitle(): String {
    val months = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
    val cal = java.util.Calendar.getInstance()
    val bnYear = cal.get(java.util.Calendar.YEAR).toString().map { if (it in '0'..'9') '০' + (it - '0') else it }.joinToString("")
    return "${months[cal.get(java.util.Calendar.MONTH)]} $bnYear"
}
private fun money(n: Double) = "৳ " + String.format(Locale.US, "%,.0f", n)

@Composable
fun RfdApp(store: RfdStore, activity: ComponentActivity) {
    var page by remember { mutableStateOf("হোম") }
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    val snack = remember { SnackbarHostState() }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                activity.contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray(Charsets.UTF_8)) }
            }.onSuccess { message = "ব্যাকআপ ফাইল সংরক্ষণ হয়েছে" }
             .onFailure { message = "ব্যাকআপ তৈরি করা যায়নি: ${it.message}" }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val json = activity.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                store.importJson(json)
                refresh++
            }.onSuccess { message = "ব্যাকআপ সফলভাবে ফিরিয়ে আনা হয়েছে" }
             .onFailure { message = "ফাইলটি সঠিক R.F.D. ব্যাকআপ নয়" }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) {
            runCatching { writePdf(activity, uri, store) }
                .onSuccess { message = "PDF রিপোর্ট সংরক্ষণ হয়েছে" }
                .onFailure { message = "PDF তৈরি করা যায়নি: ${it.message}" }
        }
    }

    LaunchedEffect(message) {
        if (message.isNotBlank()) {
            snack.showSnackbar(message)
            message = ""
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Color(0xFFFFB300), background = Pale)) {
        Scaffold(
            containerColor = Pale,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    listOf("হোম", "রিপোর্ট", "PDF", "সেটিংস").forEach { item ->
                        val icon = when(item) {
                            "হোম" -> Icons.Default.Home
                            "রিপোর্ট" -> Icons.Default.Assessment
                            "PDF" -> Icons.Default.PictureAsPdf
                            else -> Icons.Default.Settings
                        }
                        NavigationBarItem(selected = page == item, onClick = { page = item },
                            icon = { Icon(icon, null) }, label = { Text(item) })
                    }
                }
            }
        ) { padding ->
            key(refresh) {
                Column(Modifier.padding(padding).fillMaxSize()) {
                    when(page) {
                        "হোম" -> HomeScreen(store) { page = it }
                        "হাজিরা" -> AttendanceScreen(store) { page = "হোম"; refresh++ }
                        "ওভারটাইম" -> OvertimeScreen(store) { page = "হোম"; refresh++ }
                        "বেতন" -> SalaryScreen(store) { page = "হোম"; refresh++ }
                        "রিপোর্ট" -> ReportScreen(store)
                        "PDF" -> PdfScreen { pdfLauncher.launch("RFD_Report_${today()}.pdf") }
                        "ব্যাকআপ" -> BackupScreen(
                            onBackup = { backupLauncher.launch("RFD_Backup_${today()}.json") },
                            onRestore = { restoreLauncher.launch(arrayOf("application/json", "text/*")) }
                        )
                        else -> SettingsScreen(store) { page = it }
                    }
                }
            }
        }
    }
}

@Composable
fun Header(title: String, back: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(DeepGreen).padding(horizontal = 16.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) Icon(Icons.Default.ArrowBack, null, tint = Color.White, modifier = Modifier.clickable { back() }.padding(end = 16.dp))
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeScreen(store: RfdStore, onNavigate: (String) -> Unit) {
    val attendance = store.attendance()
    val ots = store.overtime()
    val salary = store.salary()
    val otTotal = ots.sumOf { it.hours * it.rate }
    val net = salary.filterKeys { it != "মোট কর্তন" }.values.sum() - (salary["মোট কর্তন"] ?: 0.0) + otTotal
    val present = attendance.count { it.status == "উপস্থিত" }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(DeepGreen, RoundedCornerShape(22.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("R.F.D.", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                Text("MD: Rakibul Hasan", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("আপনার মাসিক বেতন ও ওভারটাইম হিসাব", color = Color.White.copy(alpha = .9f))
                Spacer(Modifier.height(14.dp))
                Text("চলতি মাসের মোট আনুমানিক পাওনা", color = Color(0xFFFFE082))
                Text(money(net), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("উপস্থিতি", "$present দিন", Icons.Default.CalendarMonth, Modifier.weight(1f))
            SummaryTile("মোট OT", "${ots.sumOf { it.hours }} ঘণ্টা", Icons.Default.Schedule, Modifier.weight(1f))
        } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("OT টাকা", money(otTotal), Icons.Default.AccountBalanceWallet, Modifier.weight(1f))
            SummaryTile("বোনাস", money(salary["বোনাস"] ?: 0.0), Icons.Default.CardGiftcard, Modifier.weight(1f))
        } }
        item { ActionButton("＋  আজকের হাজিরা দিন") { onNavigate("হাজিরা") } }
        item { ActionButton("ওভারটাইমের হিসাব", Icons.Default.AccessTime) { onNavigate("ওভারটাইম") } }
        item { ActionButton("মাসিক বেতন হিসাব", Icons.Default.Payments) { onNavigate("বেতন") } }
        item { ActionButton("মাসিক রিপোর্ট", Icons.Default.Assessment) { onNavigate("রিপোর্ট") } }
        item { Text("আপনার তথ্য এই ফোনে অফলাইনে সংরক্ষিত থাকে। নিয়মিত ব্যাকআপ রাখুন.", color = Color.Gray, fontSize = 12.sp) }
    }
}

@Composable
fun SummaryTile(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Green, modifier = Modifier.size(30.dp))
            Text(title, color = Ink, fontWeight = FontWeight.Medium)
            Text(value, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
fun ActionButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Green), shape = RoundedCornerShape(15.dp)) {
        if (icon != null) Icon(icon, null)
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
@Composable
fun Page(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header(title, back)
        Column(Modifier.fillMaxSize().padding(14.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun AttendanceScreen(store: RfdStore, onBack: () -> Unit) {
    var status by remember { mutableStateOf(store.attendance().firstOrNull { it.date == today() }?.status ?: "উপস্থিত") }
    var date by remember { mutableStateOf(today()) }
    Page("হাজিরা দিন", onBack) {
        Text("তারিখ (YYYY-MM-DD)")
        OutlinedTextField(date, { date = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("হাজিরার অবস্থা নির্বাচন করুন", fontWeight = FontWeight.Bold)
        listOf("উপস্থিত", "অনুপস্থিত", "ছুটি", "কারখানা বন্ধ", "সরকারি ছুটি").forEach { s ->
            OutlinedButton(onClick = { status = s }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = if(status == s) Color(0xFFE1F5E9) else Color.White)) {
                Text((if(status == s) "✓  " else "") + s, color = Green, fontSize = 17.sp)
            }
        }
        ActionButton("হাজিরা সংরক্ষণ করুন", Icons.Default.Save) {
            store.saveAttendance(AttendanceEntry(date.trim(), status)); onBack()
        }
        Text("একই তারিখে নতুন অবস্থা সংরক্ষণ করলে আগের রেকর্ডটি আপডেট হবে.", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
fun OvertimeScreen(store: RfdStore, onBack: () -> Unit) {
    var date by remember { mutableStateOf(today()) }
    var hours by remember { mutableStateOf("2.5") }
    var rate by remember { mutableStateOf(store.otRate().toString()) }
    val amount = (hours.toDoubleOrNull() ?: 0.0) * (rate.toDoubleOrNull() ?: 0.0)
    Page("ওভারটাইম", onBack) {
        OutlinedTextField(date, { date = it }, label = { Text("তারিখ YYYY-MM-DD") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(hours, { hours = it }, label = { Text("OT ঘণ্টা") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(rate, { rate = it }, label = { Text("প্রতি ঘণ্টার OT টাকা") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F5E8))) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("এই দিনের OT টাকা")
                Text(money(amount), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            }
        }
        ActionButton("OT সংরক্ষণ করুন", Icons.Default.Save) {
            val h = hours.toDoubleOrNull(); val r = rate.toDoubleOrNull()
            if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && h != null && h >= 0 && r != null && r >= 0) {
                store.saveOtRate(r); store.saveOvertime(OtEntry(date, h, r)); onBack()
            }
        }
        Text("একই তারিখে আবার সংরক্ষণ করলে OT রেকর্ড আপডেট হবে.", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
fun SalaryScreen(store: RfdStore, onBack: () -> Unit) {
    val labels = listOf("মূল বেতন", "চিকেন বিল", "নাইট বিল", "বোনাস", "অন্যান্য আয়", "মোট কর্তন")
    val values = remember { mutableStateMapOf<String, String>().apply { store.salary().forEach { (k,v) -> put(k, v.toString()) } } }
    val ot = store.overtime().sumOf { it.hours * it.rate }
    val totalIncome = labels.filterNot { it == "মোট কর্তন" }.sumOf { values[it]?.toDoubleOrNull() ?: 0.0 } + ot
    val net = totalIncome - (values["মোট কর্তন"]?.toDoubleOrNull() ?: 0.0)
    Page("মাসিক বেতন হিসাব", onBack) {
        Text("নিজের মাসিক আয়ের তথ্য লিখুন", fontWeight = FontWeight.Bold)
        labels.forEach { name ->
            OutlinedTextField(values[name] ?: "0", { values[name] = it }, label = { Text("$name (টাকা)") },
                modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }
        Text("সংরক্ষিত OT: ${money(ot)}", color = Green, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F5E8))) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("নিট পাওনা", color = DeepGreen)
                Text(money(net), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            }
        }
        ActionButton("বেতনের তথ্য সংরক্ষণ করুন", Icons.Default.Save) {
            store.saveSalary(values.mapValues { it.value.toDoubleOrNull() ?: 0.0 }); onBack()
        }
    }
}

@Composable
fun ReportScreen(store: RfdStore) {
    val currentMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    val a = store.attendance().filter { it.date.startsWith(currentMonth) }
    val ot = store.overtime().filter { it.date.startsWith(currentMonth) }
    val salary = store.salary()
    val otMoney = ot.sumOf { it.hours * it.rate }
    val net = salary.filterKeys { it != "মোট কর্তন" }.values.sum() - (salary["মোট কর্তন"] ?: 0.0) + otMoney
    Page("মাসিক রিপোর্ট", {}) {
        Text(monthTitle(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        listOf(
            "মোট হাজিরা রেকর্ড" to "${a.size}",
            "উপস্থিতি" to "${a.count { it.status == "উপস্থিত" }} দিন",
            "অনুপস্থিতি" to "${a.count { it.status == "অনুপস্থিত" }} দিন",
            "ছুটি" to "${a.count { it.status == "ছুটি" }} দিন",
            "মোট OT" to "${ot.sumOf { it.hours }} ঘণ্টা",
            "OT টাকা" to money(otMoney),
            "নিট পাওনা" to money(net)
        ).forEach { Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(it.first); Text(it.second, fontWeight = FontWeight.Bold)
        } }
        Text("রিপোর্টটি চলতি মাসের রেকর্ড দিয়ে তৈরি। বেতন ও OT-এর নিয়ম আপনার কারখানার নীতির সঙ্গে মিলিয়ে সেটিংস করতে হবে.", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
fun PdfScreen(onCreate: () -> Unit) {
    Page("PDF রিপোর্ট", {}) {
        Text("R.F.D. মাসিক বেতন রিপোর্ট", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
        Text("আপনার সংরক্ষিত হাজিরা, OT ও বেতনের সারাংশ PDF ফাইলে তৈরি হবে।")
        ActionButton("PDF তৈরি ও সংরক্ষণ করুন", Icons.Default.PictureAsPdf, onCreate)
    }
}
@Composable
fun BackupScreen(onBackup: () -> Unit, onRestore: () -> Unit) {
    Page("ব্যাকআপ ও রিস্টোর", {}) {
        Text("আপনার ডেটা নিরাপদে সংরক্ষণ করুন", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        ActionButton("ব্যাকআপ তৈরি করুন", Icons.Default.CloudUpload, onBackup)
        ActionButton("ব্যাকআপ থেকে ফিরিয়ে আনুন", Icons.Default.Restore, onRestore)
        Text("ব্যাকআপ JSON ফাইল হিসেবে আপনার পছন্দের ফোল্ডারে সংরক্ষিত হবে। রিস্টোর করলে বর্তমান ডেটা প্রতিস্থাপিত হবে—আগে ব্যাকআপ রাখুন.", color = Color.Gray, fontSize = 12.sp)
    }
}
@Composable
fun SettingsScreen(store: RfdStore, onNavigate: (String) -> Unit) {
    Page("সেটিংস", {}) {
        Text("ব্যবহারকারীর নাম: Rakibul Hasan", fontWeight = FontWeight.Bold)
        listOf("বেতন ও OT রেট" to "বেতন", "ভাষা নির্বাচন: বাংলা" to "", "ব্যাকআপ ও রিস্টোর" to "ব্যাকআপ", "অ্যাপ সম্পর্কে" to "", "গোপনীয়তা নীতি" to "").forEach { (item, dest) ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().clickable { if(dest.isNotBlank()) onNavigate(dest) }) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(item, fontWeight = FontWeight.Medium); Icon(Icons.Default.ChevronRight, null)
                }
            }
        }
        Text("বিজ্ঞাপন: অ্যাপের মূল অফলাইন কাজ বিজ্ঞাপন ছাড়াই চলবে। AdMob সংযোগের জন্য প্রকাশক অ্যাকাউন্ট ও বিজ্ঞাপন ইউনিট আইডি প্রয়োজন; সেটি পরবর্তী প্রকাশনা ধাপে যুক্ত হবে.", color = Color.Gray, fontSize = 12.sp)
    }
}

private fun writePdf(context: Context, uri: Uri, store: RfdStore) {
    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 17f }
    val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(0, 90, 43); textSize = 24f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    canvas.drawText("R.F.D. - মাসিক বেতন রিপোর্ট", 40f, 55f, bold)
    paint.textSize = 14f
    canvas.drawText("MD: Rakibul Hasan", 40f, 82f, paint)
    canvas.drawText("তারিখ: ${today()}", 40f, 110f, paint)
    var y = 155f
    val currentMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    val attendance = store.attendance().filter { it.date.startsWith(currentMonth) }
    val ot = store.overtime().filter { it.date.startsWith(currentMonth) }
    val salary = store.salary()
    val otAmount = ot.sumOf { it.hours * it.rate }
    val net = salary.filterKeys { it != "মোট কর্তন" }.values.sum() - (salary["মোট কর্তন"] ?: 0.0) + otAmount
    val lines = listOf(
        "মাস: ${monthTitle()}",
        "মোট হাজিরা রেকর্ড: ${attendance.size}",
        "উপস্থিতি: ${attendance.count { it.status == "উপস্থিত" }} দিন",
        "অনুপস্থিতি: ${attendance.count { it.status == "অনুপস্থিত" }} দিন",
        "ছুটি: ${attendance.count { it.status == "ছুটি" }} দিন",
        "মোট OT: ${ot.sumOf { it.hours }} ঘণ্টা",
        "OT টাকা: ${money(otAmount)}",
        "মূল বেতন: ${money(salary["মূল বেতন"] ?: 0.0)}",
        "চিকেন বিল: ${money(salary["চিকেন বিল"] ?: 0.0)}",
        "নাইট বিল: ${money(salary["নাইট বিল"] ?: 0.0)}",
        "বোনাস: ${money(salary["বোনাস"] ?: 0.0)}",
        "অন্যান্য আয়: ${money(salary["অন্যান্য আয়"] ?: 0.0)}",
        "মোট কর্তন: ${money(salary["মোট কর্তন"] ?: 0.0)}",
        "নিট পাওনা: ${money(net)}"
    )
    lines.forEach { canvas.drawText(it, 40f, y, paint); y += 34f }
    canvas.drawText("প্রস্তুত করেছে: R.F.D.", 40f, 790f, paint)
    doc.finishPage(page)
    context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) } ?: error("Cannot open output file")
    doc.close()
}
