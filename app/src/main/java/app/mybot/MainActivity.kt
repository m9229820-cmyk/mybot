package app.mybot

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Bg = Color(0xFF1A1816)
private val Surf = Color(0xFF262320)
private val Surf2 = Color(0xFF312D29)
private val Ink = Color(0xFFF1EADC)
private val Mute = Color(0xFF9E9585)
private val Gold = Color(0xFFE2A94B)
private val Err = Color(0xFFE57A6B)

class Msg(val role: String, val text: String, val err: Boolean = false, val fresh: Boolean = false) { val id = System.nanoTime() }
class Conv(t: String) { var title by mutableStateOf(t); val msgs = mutableStateListOf<Msg>() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent { App(getSharedPreferences("bot", Context.MODE_PRIVATE)) }
    }
}

suspend fun ask(provider: String, key: String, msgs: List<Msg>): String = withContext(Dispatchers.IO) {
    val (url, model) = when (provider) {
        "Groq" -> "https://api.groq.com/openai/v1/chat/completions" to "llama-3.3-70b-versatile"
        "Gemini" -> "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions" to "gemini-2.5-flash"
        else -> "https://openrouter.ai/api/v1/chat/completions" to "meta-llama/llama-3.3-70b-instruct:free"
    }
    val arr = JSONArray().put(JSONObject().put("role", "system").put("content", "أنت مساعد ذكي ودود. رد بنفس لغة المستخدم بوضوح واختصار."))
    msgs.filter { !it.err }.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.text)) }
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = "POST"; c.connectTimeout = 20000; c.readTimeout = 60000; c.doOutput = true
    c.setRequestProperty("Authorization", "Bearer $key"); c.setRequestProperty("Content-Type", "application/json")
    c.outputStream.use { it.write(JSONObject().put("model", model).put("messages", arr).toString().toByteArray()) }
    val code = c.responseCode
    val stream = if (code in 200..299) c.inputStream else c.errorStream
    val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
    if (code !in 200..299) throw Exception("خطأ $code: " + body.take(150))
    JSONObject(body).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
}

@Composable
fun App(p: SharedPreferences) {
    var step by remember { mutableIntStateOf(if (p.getBoolean("ready", false)) 2 else 0) }
    var name by remember { mutableStateOf(p.getString("name", "رفيق") ?: "رفيق") }
    var provider by remember { mutableStateOf(p.getString("provider", "Groq") ?: "Groq") }
    var key by remember { mutableStateOf(p.getString("key", "") ?: "") }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = darkColorScheme(primary = Gold, surface = Bg, background = Bg)) {
            Box(Modifier.fillMaxSize().background(Bg)) {
                AnimatedContent(step, transitionSpec = { (fadeIn(tween(400)) + slideInHorizontally(tween(450)) { -it / 8 }) togetherWith fadeOut(tween(200)) }, label = "nav") { s ->
                    when (s) {
                        0 -> Welcome { step = 1 }
                        1 -> Setup(name, { name = it.take(14) }, provider, { provider = it }, key, { key = it }) {
                            p.edit().putString("name", name).putString("provider", provider).putString("key", key).putBoolean("ready", true).apply(); step = 2
                        }
                        else -> Chat(name, provider, key) { step = 1 }
                    }
                }
            }
        }
    }
}

@Composable
fun Mark(sz: Dp, tint: Color = Gold) {
    Canvas(Modifier.size(sz)) {
        val w = size.width; val c = Offset(w / 2, w / 2); val s = w * 0.26f
        drawCircle(tint, w * 0.49f, c)
        val pa = Path()
        pa.moveTo(c.x, c.y - s); pa.quadraticBezierTo(c.x, c.y, c.x + s, c.y)
        pa.quadraticBezierTo(c.x, c.y, c.x, c.y + s); pa.quadraticBezierTo(c.x, c.y, c.x - s, c.y)
        pa.quadraticBezierTo(c.x, c.y, c.x, c.y - s); pa.close()
        drawPath(pa, Bg)
    }
}

@Composable
fun Cta(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val h = LocalHapticFeedback.current
    Button(
        onClick = { h.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }, enabled = enabled,
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Bg, disabledContainerColor = Surf2, disabledContentColor = Mute)
    ) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
}

@Composable
fun Welcome(onDone: () -> Unit) {
    val pages = listOf(
        "أهلاً بك" to "بوت يسولف معك، ويفهم أسئلتك، ويساعدك بأي شي، وكله من جوالك.",
        "أنت المتحكم" to "مفتاحك يبقى على جوالك، وأي شي حساس ما يصير إلا بموافقتك.",
        "مجاني وبسيط" to "اربط مزوداً مجانياً خلال دقيقة، وابدأ أول محادثة."
    )
    val st = rememberPagerState { pages.size }
    val sc = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(st, Modifier.weight(1f)) { i ->
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Mark(96.dp); Spacer(Modifier.height(40.dp))
                Text(pages[i].first, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text(pages[i].second, color = Mute, fontSize = 16.sp, lineHeight = 28.sp, textAlign = TextAlign.Center)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
            pages.indices.forEach { i ->
                val w by animateDpAsState(if (i == st.currentPage) 26.dp else 8.dp, label = "d")
                Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(if (i == st.currentPage) Gold else Surf2))
            }
        }
        Cta(if (st.currentPage == pages.lastIndex) "ابدأ" else "التالي") {
            if (st.currentPage == pages.lastIndex) onDone() else sc.launch { st.animateScrollToPage(st.currentPage + 1) }
        }
    }
}

@Composable
fun Field(v: String, on: (String) -> Unit, hint: String, secret: Boolean = false) = OutlinedTextField(
    value = v, onValueChange = on, singleLine = true, placeholder = { Text(hint, color = Mute) },
    visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    shape = RoundedCornerShape(16.dp),
    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Gold, unfocusedBorderColor = Surf2, focusedTextColor = Ink,
        unfocusedTextColor = Ink, cursorColor = Gold, focusedContainerColor = Surf, unfocusedContainerColor = Surf),
    modifier = Modifier.fillMaxWidth()
)

@Composable
fun Setup(name: String, onName: (String) -> Unit, provider: String, onProv: (String) -> Unit, key: String, onKey: (String) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(28.dp)) {
        Spacer(Modifier.height(24.dp)); Mark(48.dp); Spacer(Modifier.height(24.dp))
        Text("خلنا نجهّز بوتك", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("خطوتين بس، والمفتاح يبقى على جوالك.", color = Mute, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
        Text("اسم البوت", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)); Field(name, onName, "رفيق")
        Text("المزود", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Groq", "Gemini", "OpenRouter").forEach { n ->
                val on = n == provider
                val bg by animateColorAsState(if (on) Gold else Surf, label = "c")
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(bg).clickable { onProv(n) }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Text(n, color = if (on) Bg else Ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Text("المفتاح", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp)); Field(key, onKey, "الصق المفتاح هنا", true)
        Text("تجيبه مجاناً من موقع المزود، بدون بطاقة بنكية.", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.weight(1f))
        Cta("ابدأ المحادثة", key.isNotBlank()) { onDone() }
    }
}

@Composable
fun BotText(m: Msg, done: MutableSet<Long>) {
    val anim = m.fresh && m.id !in done
    var n by remember { mutableIntStateOf(if (anim) 0 else m.text.length) }
    LaunchedEffect(m.id) {
        if (anim) { while (n < m.text.length) { n = minOf(m.text.length, n + 3); delay(14) }; done.add(m.id) }
    }
    Text(m.text.take(n), color = if (m.err) Err else Ink, fontSize = 16.sp, lineHeight = 27.sp)
}

@Composable
fun Dots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 10.dp)) {
        for (i in 0..2) {
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, delayMillis = i * 160), RepeatMode.Reverse), label = "a$i")
            Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(Gold))
        }
    }
}

@Composable
fun Chat(name: String, provider: String, key: String, onSettings: () -> Unit) {
    val convs = remember { mutableStateListOf(Conv("محادثة جديدة")) }
    var cur by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    val done = remember { mutableSetOf<Long>() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val sc = rememberCoroutineScope()
    val ls = rememberLazyListState()
    val hap = LocalHapticFeedback.current
    val c = convs[cur]
    LaunchedEffect(c.msgs.size, loading) { if (c.msgs.isNotEmpty()) ls.animateScrollToItem(c.msgs.size) }

    fun send(t: String) {
        if (t.isBlank() || loading) return
        hap.performHapticFeedback(HapticFeedbackType.LongPress)
        if (c.msgs.isEmpty()) c.title = t.trim().take(26)
        c.msgs.add(Msg("user", t.trim())); input = ""; loading = true
        sc.launch {
            try { c.msgs.add(Msg("assistant", ask(provider, key, c.msgs.toList()), fresh = true)) }
            catch (e: Exception) { c.msgs.add(Msg("assistant", "تعذّر الرد: ${e.message}", err = true, fresh = true)) }
            finally { loading = false }
        }
    }

    ModalNavigationDrawer(drawerState = drawer, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = Surf) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Mark(30.dp); Spacer(Modifier.width(12.dp)); Text(name, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(22.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surf2).clickable {
                    convs.add(0, Conv("محادثة جديدة")); cur = 0; sc.launch { drawer.close() }
                }.padding(16.dp)) { Text("+  محادثة جديدة", color = Gold, fontWeight = FontWeight.SemiBold) }
                Text("المحادثات", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(convs) { i, cv ->
                        Text(cv.title, color = if (i == cur) Gold else Ink, maxLines = 1,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { cur = i; sc.launch { drawer.close() } }.padding(vertical = 14.dp, horizontal = 8.dp))
                    }
                }
                Text("الإعدادات", color = Mute, modifier = Modifier.fillMaxWidth().clickable { onSettings() }.padding(vertical = 14.dp))
            }
        }
    }) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { sc.launch { drawer.open() } }, contentAlignment = Alignment.Center) { Text("☰", color = Ink, fontSize = 20.sp) }
                Spacer(Modifier.width(8.dp)); Mark(26.dp); Spacer(Modifier.width(10.dp))
                Column { Text(name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Text(provider, color = Mute, fontSize = 12.sp) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (c.msgs.isEmpty() && !loading) {
                    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Mark(64.dp); Spacer(Modifier.height(22.dp))
                        Text("وش تبي نسوي اليوم؟", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(24.dp))
                        listOf("لخّص لي فكرة معقدة ببساطة", "ساعدني أكتب رسالة", "اشرح لي كود برمجي").forEach { s ->
                            Box(Modifier.padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp)).background(Surf).clickable { send(s) }.padding(horizontal = 18.dp, vertical = 12.dp)) { Text(s, color = Ink, fontSize = 15.sp) }
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize(), state = ls, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        items(c.msgs.toList(), key = { it.id }) { m ->
                            if (m.role == "user") Row(Modifier.fillMaxWidth()) {
                                Box(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)).background(Surf2).padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    Text(m.text, color = Ink, fontSize = 16.sp, lineHeight = 26.sp)
                                }
                            } else Row(verticalAlignment = Alignment.Top) {
                                Box(Modifier.padding(top = 4.dp)) { Mark(24.dp) }; Spacer(Modifier.width(12.dp))
                                Box(Modifier.weight(1f)) { BotText(m, done) }
                            }
                        }
                        if (loading) item { Row(verticalAlignment = Alignment.CenterVertically) { Mark(24.dp); Spacer(Modifier.width(12.dp)); Dots() } }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(14.dp).clip(RoundedCornerShape(28.dp)).background(Surf).padding(start = 6.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), maxLines = 5,
                    placeholder = { Text("اكتب رسالتك…", color = Mute) },
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Gold)
                )
                val on = input.isNotBlank() && !loading
                val a by animateFloatAsState(if (on) 1f else 0.35f, label = "send")
                Box(Modifier.size(44.dp).alpha(a).clip(CircleShape).background(Gold).clickable(enabled = on) { send(input) }, contentAlignment = Alignment.Center) {
                    Text("↑", color = Bg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
