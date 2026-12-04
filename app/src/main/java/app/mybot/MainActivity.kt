package app.mybot

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF161338)
private val Ink2 = Color(0xFF2A2766)
private val Snow = Color(0xFFF7F5FF)
private val Mute = Color(0xFFB9B5E6)
private val Lilac = Color(0xFF8E86FF)
private val Swatches = listOf(0xFFF7F5FF, 0xFFFFB48A, 0xFF7CE8C9, 0xFF8E86FF, 0xFFFF9DB5).map { Color(it) }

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

@Composable
fun App(p: SharedPreferences) {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(p.getString("name", "ميرا") ?: "ميرا") }
    var color by remember { mutableStateOf(Swatches[0]) }
    var provider by remember { mutableStateOf(p.getString("provider", "Groq") ?: "Groq") }
    var key by remember { mutableStateOf(p.getString("key", "") ?: "") }
    var saved by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink2, Ink)))) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        (fadeIn(tween(450)) + slideInHorizontally(tween(500)) { -it / 6 }) togetherWith fadeOut(tween(250))
                    },
                    label = "screens"
                ) { s ->
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (s > 0) Row(Modifier.fillMaxWidth()) {
                            TextButton(onClick = { step = s - 1 }) { Text("رجوع", color = Mute) }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Blob(color, if (s == 0) 170.dp else 120.dp)
                        }
                        when (s) {
                            0 -> {
                                Title("أهلاً، أنا بوتك")
                                Sub("أسولف معك وأشتغل بدالك. مجاني، وما أسوي شي حساس إلا بموافقتك.")
                                Primary("ابدأ") { step = 1 }
                            }
                            1 -> {
                                Title("وش تبي تسمّي بوتك؟")
                                Field(name, { name = it.take(14) }, "اسم البوت")
                                Spacer(Modifier.height(22.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Swatches.forEach { c ->
                                        val sel = c == color
                                        val sc by animateFloatAsState(if (sel) 1.15f else 1f, label = "sw")
                                        Box(
                                            Modifier.size(42.dp).scale(sc).clip(CircleShape).background(c)
                                                .border(3.dp, if (sel) Snow else Color.Transparent, CircleShape)
                                                .clickable { color = c }
                                        )
                                    }
                                }
                                Primary("التالي") { step = 2 }
                            }
                            else -> {
                                Title("اربط عقل ${name.ifBlank { "البوت" }}")
                                Sub("اختر مزوداً مجانياً والصق مفتاحه. المفتاح يبقى على جوالك فقط.")
                                Spacer(Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Groq", "Gemini", "OpenRouter").forEach { n ->
                                        val on = n == provider
                                        val bg by animateColorAsState(if (on) Lilac else Color.Transparent, label = "chip")
                                        Box(
                                            Modifier.clip(RoundedCornerShape(30.dp)).background(bg)
                                                .border(1.5.dp, if (on) Lilac else Mute.copy(alpha = .3f), RoundedCornerShape(30.dp))
                                                .clickable { provider = n }.padding(horizontal = 18.dp, vertical = 10.dp)
                                        ) { Text(n, color = if (on) Ink else Mute, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
                                    }
                                }
                                Field(key, { key = it; saved = false }, "الصق المفتاح هنا", secret = true)
                                Text("تجيب المفتاح مجاناً من موقع المزود، وبدون بطاقة بنكية.", color = Mute, fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 10.dp), textAlign = TextAlign.Center)
                                Primary(if (saved) "تم الحفظ" else "جرّب البوت") {
                                    p.edit().putString("name", name).putString("provider", provider).putString("key", key).apply()
                                    saved = true
                                }
                            }
                        }
                        Dots(s)
                    }
                }
            }
        }
    }
}

@Composable
fun Blob(color: Color, size: Dp) {
    val t = rememberInfiniteTransition(label = "blob")
    val fy by t.animateFloat(0f, -10f, infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f")
    val m by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "m")
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable<Float>(keyframes { durationMillis = 5000; 1f at 0; 1f at 4600; 0.1f at 4800; 1f at 5000 }),
        label = "k"
    )
    val c by animateColorAsState(color, tween(500), label = "c")
    val shape = RoundedCornerShape(
        topStartPercent = (58 - 12 * m).toInt(), topEndPercent = (42 + 12 * m).toInt(),
        bottomEndPercent = (52 - 8 * m).toInt(), bottomStartPercent = (48 + 8 * m).toInt()
    )
    Box(
        Modifier.graphicsLayer { translationY = fy.dp.toPx() }
            .size(size, size * 0.93f)
            .shadow(28.dp, shape, ambientColor = c, spotColor = c)
            .background(c, shape),
        contentAlignment = Alignment.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(size * 0.15f)) {
            listOf(-8f, 8f).forEach { r ->
                Box(
                    Modifier.size(size * 0.1f, size * 0.18f)
                        .graphicsLayer { scaleY = blink; rotationZ = r }
                        .background(Ink, RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
fun Title(s: String) = Text(s, color = Snow, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

@Composable
fun Sub(s: String) = Text(s, color = Mute, fontSize = 15.sp, lineHeight = 26.sp, textAlign = TextAlign.Center,
    modifier = Modifier.padding(top = 10.dp))

@Composable
fun Field(v: String, on: (String) -> Unit, hint: String, secret: Boolean = false) = OutlinedTextField(
    value = v, onValueChange = on, singleLine = true, placeholder = { Text(hint, color = Mute.copy(alpha = .6f)) },
    visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    shape = RoundedCornerShape(16.dp),
    colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Lilac, unfocusedBorderColor = Mute.copy(alpha = .3f),
        focusedTextColor = Snow, unfocusedTextColor = Snow, cursorColor = Lilac
    ),
    modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
)

@Composable
fun Primary(label: String, onClick: () -> Unit) = Button(
    onClick = onClick, shape = RoundedCornerShape(18.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Snow, contentColor = Ink),
    modifier = Modifier.fillMaxWidth().height(54.dp).padding(top = 0.dp).then(Modifier)
) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }

@Composable
fun Dots(cur: Int) = Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
    for (i in 0..2) {
        val w by animateDpAsState(if (i == cur) 24.dp else 7.dp, label = "dot")
        Box(Modifier.width(w).height(7.dp).clip(CircleShape).background(Mute.copy(alpha = if (i == cur) 1f else .35f)))
    }
}
