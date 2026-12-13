package com.rafeeq.bac

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val ComponentActivity.store by preferencesDataStore("rafeeq")
private val STATE_KEY = stringPreferencesKey("state")

private data class Palette(val bg: Color, val card: Color, val ink: Color, val muted: Color, val accent: Color, val soft: Color)
private val palettes = mapOf(
    "green" to Palette(Color(0xFFF5F4EE), Color.White, Color(0xFF1D2B25), Color(0xFF77827B), Color(0xFF286B59), Color(0xFFE6F0EB)),
    "purple" to Palette(Color(0xFF101426), Color(0xFF1B2039), Color(0xFFF1F0FF), Color(0xFFA8ADC9), Color(0xFF9B8CFF), Color(0xFF302B55)),
    "dark" to Palette(Color(0xFF171B19), Color(0xFF242B27), Color(0xFFF2F5F2), Color(0xFFADB8B1), Color(0xFF78BBA5), Color(0xFF30483F)),
    "light" to Palette(Color.White, Color(0xFFF4F6F4), Color(0xFF1D2B25), Color(0xFF77827B), Color(0xFF286B59), Color(0xFFE6F0EB))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RafeeqApp(this) }
    }
}

@Composable
private fun RafeeqApp(activity: MainActivity) {
    var theme by remember { mutableStateOf("green") }
    var branch by remember { mutableStateOf("العلمي") }
    var page by remember { mutableStateOf("الرئيسية") }
    var tasks by remember { mutableStateOf(listOf("مراجعة درس الفيزياء", "حل تمارين الرياضيات")) }
    var completed by remember { mutableStateOf(setOf<Int>()) }
    var notes by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("الفيزياء") }
    var cards by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    val scope = rememberCoroutineScope()
    var addTaskDialog by remember { mutableStateOf(false) }
    var taskDraft by remember { mutableStateOf("") }
    var addCardDialog by remember { mutableStateOf(false) }
    var questionDraft by remember { mutableStateOf("") }
    var answerDraft by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val raw = activity.store.data.first()[STATE_KEY]
        if (!raw.isNullOrBlank()) runCatching {
            val obj = JSONObject(raw)
            theme = obj.optString("theme", "green")
            branch = obj.optString("branch", "العلمي")
            notes = obj.optString("notes", "")
            selectedSubject = obj.optString("subject", "الفيزياء")
            val ta = obj.optJSONArray("tasks") ?: JSONArray()
            tasks = (0 until ta.length()).map { ta.getString(it) }
            val ca = obj.optJSONArray("completed") ?: JSONArray()
            completed = (0 until ca.length()).map { ca.getInt(it) }.toSet()
            val fa = obj.optJSONArray("cards") ?: JSONArray()
            cards = (0 until fa.length()).map { fa.getJSONObject(it).optString("q") to fa.getJSONObject(it).optString("a") }
        }
    }
    LaunchedEffect(theme, branch, tasks, completed, notes, selectedSubject, cards) {
        val obj = JSONObject().put("theme", theme).put("branch", branch).put("notes", notes).put("subject", selectedSubject)
        obj.put("tasks", JSONArray(tasks))
        obj.put("completed", JSONArray(completed.toList()))
        val arr = JSONArray()
        cards.forEach { arr.put(JSONObject().put("q", it.first).put("a", it.second)) }
        obj.put("cards", arr)
        activity.store.edit { it[STATE_KEY] = obj.toString() }
    }

    val p = palettes[theme] ?: palettes.getValue("green")
    MaterialTheme(colorScheme = lightColorScheme(background = p.bg, surface = p.card, primary = p.accent, onBackground = p.ink, onSurface = p.ink)) {
        Surface(Modifier.fillMaxSize(), color = p.bg) {
            Column {
                TopBar(p, branch) { branch = it }
                Box(Modifier.weight(1f)) {
                    when (page) {
                        "الرئيسية" -> HomePage(p, tasks, completed, selectedSubject) { page = it }
                        "المواد" -> SubjectsPage(p, selectedSubject) { selectedSubject = it }
                        "المهام" -> TasksPage(p, tasks, completed, { addTaskDialog = true }) { index ->
                            completed = if (index in completed) completed - index else completed + index
                        }
                        "البطاقات" -> CardsPage(p, cards, { addCardDialog = true })
                        "الملاحظات" -> NotesPage(p, notes) { notes = it }
                        "الإعدادات" -> SettingsPage(p, theme, { theme = it }, branch, { branch = it })
                        "المؤقت" -> FocusPage(p)
                    }
                }
                BottomNav(p, page) { page = it }
            }
        }
    }
    if (addTaskDialog) AlertDialog(
        onDismissRequest = { addTaskDialog = false },
        title = { Text("إضافة مهمة") },
        text = { OutlinedTextField(taskDraft, { taskDraft = it }, label = { Text("اسم المهمة") }) },
        confirmButton = { TextButton(onClick = {
            if (taskDraft.isNotBlank()) tasks = tasks + taskDraft
            taskDraft = ""; addTaskDialog = false
        }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = { addTaskDialog = false }) { Text("إلغاء") } }
    )
    if (addCardDialog) AlertDialog(
        onDismissRequest = { addCardDialog = false },
        title = { Text("بطاقة مراجعة جديدة") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(questionDraft, { questionDraft = it }, label = { Text("السؤال") })
            OutlinedTextField(answerDraft, { answerDraft = it }, label = { Text("الجواب") })
        } },
        confirmButton = { TextButton(onClick = {
            if (questionDraft.isNotBlank() && answerDraft.isNotBlank()) cards = cards + (questionDraft to answerDraft)
            questionDraft = ""; answerDraft = ""; addCardDialog = false
        }) { Text("إضافة") } },
        dismissButton = { TextButton(onClick = { addCardDialog = false }) { Text("إلغاء") } }
    )
}

@Composable
private fun TopBar(p: Palette, branch: String, onBranch: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(p.card).padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("رَفيق", color = p.ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Text("رفيق رحلتك نحو البكالوريا", color = p.muted, fontSize = 11.sp)
        }
        Text(branch, color = p.accent, fontWeight = FontWeight.Bold,
            modifier = Modifier.background(p.soft, CircleShape).clickable { onBranch(if (branch == "العلمي") "الأدبي" else "العلمي") }.padding(horizontal = 15.dp, vertical = 9.dp))
    }
}

@Composable
private fun HomePage(p: Palette, tasks: List<String>, completed: Set<Int>, subject: String, navigate: (String) -> Unit) {
    val progress = if (tasks.isEmpty()) 0 else (completed.size * 100 / tasks.size).coerceAtMost(100)
    LazyColumn(Modifier.fillMaxSize().padding(17.dp), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(p.accent, RoundedCornerShape(26.dp)).padding(21.dp)) {
                Text("خطوة صغيرة اليوم، بتقرّبك من هدفك", color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text("أهلاً بك في رحلتك!", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("إنجاز مهامك اليوم", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(7.dp))
                        LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Color.White, trackColor = Color.White.copy(alpha = .25f))
                    }
                    Text("$progress%", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                StatCard(p, "${tasks.size}", "مهام", Modifier.weight(1f))
                StatCard(p, "$progress%", "إنجاز", Modifier.weight(1f))
                StatCard(p, subject, "مادة اليوم", Modifier.weight(1f))
            }
        }
        item { Text("مساحتك الدراسية", color = p.ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold) }
        item { FeatureRow(p, Icons.Default.MenuBook, "المواد الدراسية", "تابع موادك واختر أولوية اليوم") { navigate("المواد") } }
        item { FeatureRow(p, Icons.Default.CheckCircle, "مهام اليوم", "خطط وأنجز وتابع تقدمك") { navigate("المهام") } }
        item { FeatureRow(p, Icons.Default.Style, "بطاقات المراجعة", "ثبّت المعلومات بطريقة السؤال والجواب") { navigate("البطاقات") } }
        item { FeatureRow(p, Icons.Default.Timer, "جلسة التركيز", "خصص وقتاً للدراسة دون تشتيت") { navigate("المؤقت") } }
        item { FeatureRow(p, Icons.Default.EditNote, "ملاحظاتي", "احتفظ بأفكارك وملاحظاتك") { navigate("الملاحظات") } }
    }
}

@Composable private fun StatCard(p: Palette, value: String, label: String, modifier: Modifier) {
    Column(modifier.background(p.card, RoundedCornerShape(17.dp)).padding(vertical = 14.dp, horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textAlign = TextAlign.Center)
        Text(label, color = p.muted, fontSize = 11.sp)
    }
}
@Composable private fun FeatureRow(p: Palette, icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(45.dp).background(p.soft, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = p.accent) }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = p.ink, fontWeight = FontWeight.Bold)
            Text(detail, color = p.muted, fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronLeft, null, tint = p.muted)
    }
}

@Composable private fun SubjectsPage(p: Palette, selected: String, onSelect: (String) -> Unit) {
    val subjects = listOf("الرياضيات", "الفيزياء", "الكيمياء", "علم الأحياء", "اللغة العربية", "اللغة الإنكليزية", "اللغة الفرنسية", "التربية الوطنية")
    LazyColumn(Modifier.fillMaxSize().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("موادي الدراسية", color = p.ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold); Text("اختر المادة التي تريد التركيز عليها", color = p.muted) }
        items(subjects) { name ->
            Row(Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(17.dp)).clickable { onSelect(name) }.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("📚", fontSize = 22.sp)
                Text(name, Modifier.weight(1f).padding(start = 12.dp), color = p.ink, fontWeight = FontWeight.SemiBold)
                RadioButton(selected == name, { onSelect(name) })
            }
        }
        item { Text("تنبيه: أسماء المواد هنا قائمة أولية وليست فهرساً رسمياً كاملاً للمنهاج السوري.", color = p.muted, fontSize = 11.sp) }
    }
}

@Composable private fun TasksPage(p: Palette, tasks: List<String>, completed: Set<Int>, add: () -> Unit, toggle: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("مهام اليوم", Modifier.weight(1f), color = p.ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                Button(onClick = add, colors = ButtonDefaults.buttonColors(containerColor = p.accent)) { Icon(Icons.Default.Add, null); Text("إضافة") }
            }
        }
        items(tasks.indices.toList()) { i ->
            Row(Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(16.dp)).clickable { toggle(i) }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(i in completed, { toggle(i) })
                Text(tasks[i], Modifier.weight(1f), color = p.ink)
                if (i in completed) Text("تم", color = p.accent, fontWeight = FontWeight.Bold)
            }
        }
        if (tasks.isEmpty()) item { Text("لا توجد مهام بعد. أضف أول مهمة لك.", color = p.muted) }
    }
}

@Composable private fun CardsPage(p: Palette, cards: List<Pair<String, String>>, add: () -> Unit) {
    var revealed by remember { mutableStateOf(setOf<Int>()) }
    LazyColumn(Modifier.fillMaxSize().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("بطاقات المراجعة", color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold); Text("اختبر ذاكرتك بسؤال وجواب", color = p.muted) }
                Button(onClick = add, colors = ButtonDefaults.buttonColors(containerColor = p.accent)) { Icon(Icons.Default.Add, null); Text("بطاقة") }
            }
        }
        if (cards.isEmpty()) item { Text("أنشئ أول بطاقة مراجعة لك.", color = p.muted) }
        items(cards.indices.toList()) { i ->
            Column(Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(18.dp)).clickable {
                revealed = if (i in revealed) revealed - i else revealed + i
            }.padding(17.dp)) {
                Text("السؤال ${i + 1}", color = p.accent, fontWeight = FontWeight.Bold)
                Text(cards[i].first, color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(if (i in revealed) "الجواب: ${cards[i].second}" else "اضغط لإظهار الجواب", color = p.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable private fun NotesPage(p: Palette, notes: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(17.dp)) {
        Text("ملاحظاتي", color = p.ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Text("تُحفظ ملاحظاتك تلقائياً على جهازك", color = p.muted)
        Spacer(Modifier.height(13.dp))
        OutlinedTextField(notes, onChange, Modifier.fillMaxSize(), placeholder = { Text("اكتب ملاحظاتك هنا...") }, shape = RoundedCornerShape(18.dp))
    }
}

@Composable private fun SettingsPage(p: Palette, theme: String, setTheme: (String) -> Unit, branch: String, setBranch: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("الإعدادات", color = p.ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold); Text("خصص رفيقك كما تحب", color = p.muted) }
        item { Text("ألوان التطبيق", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        items(listOf("green" to "الأخضر والعاجي", "purple" to "الكحلي والبنفسجي", "dark" to "داكن", "light" to "فاتح")) { item ->
            Row(Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(15.dp)).clickable { setTheme(item.first) }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(item.second, Modifier.weight(1f), color = p.ink)
                RadioButton(theme == item.first, { setTheme(item.first) })
            }
        }
        item { Text("الفرع الدراسي", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("العلمي", "الأدبي").forEach { b -> FilterChip(selected = branch == b, onClick = { setBranch(b) }, label = { Text(b) }) }
            }
        }
        item { Text("المساعد الذكي وفهرس المنهاج الرسمي يحتاجان ربطاً بمصادر وخدمة آمنة قبل تفعيلهما؛ غير مفعّلين في هذه النسخة الأولية.", color = p.muted, fontSize = 11.sp) }
    }
}

@Composable private fun FocusPage(p: Palette) {
    var duration by remember { mutableIntStateOf(25) }
    var started by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("جلسة التركيز", color = p.ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Text("اختر مدة مناسبة وابدأ", color = p.muted)
        Spacer(Modifier.height(25.dp))
        Text("%02d:00".format(duration), color = p.accent, fontSize = 52.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(15, 25, 45, 60).forEach { d -> FilterChip(selected = duration == d, onClick = { duration = d }, label = { Text("$d د") }) }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = { started = !started }, colors = ButtonDefaults.buttonColors(containerColor = p.accent)) { Text(if (started) "إيقاف الجلسة" else "ابدأ التركيز") }
        Text(if (started) "تم تفعيل وضع الجلسة شكلياً؛ العد التنازلي والتنبيه سيُستكملان في مرحلة الاختبار." else "ابدأ عندما تكون مستعداً.", color = p.muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable private fun BottomNav(p: Palette, selected: String, onSelect: (String) -> Unit) {
    val destinations = listOf(
        "الرئيسية" to Icons.Default.Home, "المواد" to Icons.Default.MenuBook, "المهام" to Icons.Default.CheckCircle,
        "البطاقات" to Icons.Default.Style, "الملاحظات" to Icons.Default.EditNote, "الإعدادات" to Icons.Default.Settings
    )
    Row(Modifier.fillMaxWidth().background(p.card).padding(horizontal = 3.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        destinations.forEach { (name, icon) ->
            Column(Modifier.weight(1f).clickable { onSelect(name) }.background(if (selected == name) p.soft else Color.Transparent, RoundedCornerShape(12.dp)).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = if (selected == name) p.accent else p.muted, modifier = Modifier.size(20.dp))
                Text(name, color = if (selected == name) p.accent else p.muted, fontSize = 9.sp, maxLines = 1)
            }
        }
        Column(Modifier.weight(1f).clickable { onSelect("المؤقت") }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Timer, null, tint = if (selected == "المؤقت") p.accent else p.muted, modifier = Modifier.size(20.dp))
            Text("المؤقت", color = if (selected == "المؤقت") p.accent else p.muted, fontSize = 9.sp)
        }
    }
}
