package com.yumm.koshkavpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    private lateinit var vpnPermissionLauncher: ActivityResultLauncher<Intent>
    private var pendingConnect = false

    private val viewModel by lazy { MainViewModel(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        vpnPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK && pendingConnect) {
                pendingConnect = false
                startVpnService(connect = true)
            }
        }
        setContent {
            KoshkaScreen(
                viewModel = viewModel,
                onConnectClick = { requestConnect() },
            )
        }
    }

    private fun requestConnect() {
        val intent: Intent? = VpnService.prepare(this)
        if (intent != null) {
            pendingConnect = true
            vpnPermissionLauncher.launch(intent)
        } else {
            startVpnService(connect = true)
        }
    }

    private fun startVpnService(connect: Boolean) {
        val action = if (connect) KoshkaVpnService.ACTION_CONNECT else KoshkaVpnService.ACTION_DISCONNECT
        val intent = Intent(this, KoshkaVpnService::class.java).setAction(action)
        ContextCompat.startForegroundService(this, intent)
        viewModel.setConnected(connect)
    }
}

class MainViewModel(context: android.content.Context) {
    private val configManager = RemoteConfigManager(context)

    var connected by mutableStateOf(false)
        private set

    var serverName by mutableStateOf(configManager.cached().serverName)
        private set

    var refreshing by mutableStateOf(false)
        private set

    fun setConnected(value: Boolean) {
        connected = value
    }

    suspend fun refreshConfig() {
        refreshing = true
        try {
            serverName = configManager.refresh().serverName
        } finally {
            refreshing = false
        }
    }
}

private val SkyColor = Color(0xFF090A14)
private val NightColor = Color(0xFF0D1020)
private val GrassColor = Color(0xFF123322)
private val GrassLight = Color(0xFF1C4A32)
private val CatBody = Color(0xFF14141F)
private val CatBodyDark = Color(0xFF0A0A12)
private val Emerald = Color(0xFF00FF88)
private val EmeraldDim = Color(0xFF00B862)
private val MoonColor = Color(0xFFF4F1DE)
private val MoonDark = Color(0xFFD9D4B8)
private val MutedColor = Color(0xFF7A8B80)
private val ShieldColor = Color(0xFF00FF88)

@Composable
fun KoshkaScreen(viewModel: MainViewModel, onConnectClick: () -> Unit) {
    LaunchedEffect(Unit) { viewModel.refreshConfig() }

    Surface(modifier = Modifier.fillMaxSize(), color = SkyColor) {
        Box(modifier = Modifier.fillMaxSize()) {
            PixelScene(
                connected = viewModel.connected,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "KOSHKA VPN",
                    color = Emerald,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 4.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = viewModel.serverName.uppercase(),
                    color = MutedColor,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (viewModel.connected) "SECURED • ONLINE" else "OFFLINE",
                    color = if (viewModel.connected) Emerald else MutedColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                )
                Spacer(modifier = Modifier.weight(1f))
                PixelButton(
                    label = if (viewModel.connected) "[ DISCONNECT ]" else "[ CONNECT ]",
                    primary = !viewModel.connected,
                    onClick = onConnectClick,
                )
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}

@Composable
private fun PixelButton(label: String, primary: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val baseColor = if (primary) Emerald else EmeraldDim
    val bgColor = if (pressed) baseColor.copy(alpha = 0.9f) else baseColor.copy(alpha = 0.14f)
    val borderColor = if (pressed) Color.White else baseColor

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(bgColor, RoundedCornerShape(2.dp))
            .border(3.dp, borderColor, RoundedCornerShape(2.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (pressed) Color.White else baseColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
        )
    }
}

@Composable
private fun PixelScene(connected: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "koshka")
    val shieldAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "shield",
    )
    val zzzPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
        label = "zzz",
    )
    val starPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
        label = "stars",
    )

    val stars = remember {
        List(60) {
            Star(
                x = Random.nextFloat(),
                y = Random.nextFloat() * 0.62f,
                size = if (Random.nextBoolean()) 3f else 2f,
                phase = Random.nextFloat(),
            )
        }
    }

    Canvas(modifier = modifier) {
        drawNightSky(stars, starPhase)
        drawMoon()
        drawGrass()
        drawCat(connected, shieldAngle, zzzPhase, size.width, size.height)
    }
}

private data class Star(val x: Float, val y: Float, val size: Float, val phase: Float)

private fun DrawScope.drawNightSky(stars: List<Star>, phase: Float) {
    drawRect(SkyColor)
    drawRect(NightColor, topLeft = Offset(0f, size.height * 0.55f), size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.45f))
    for (star in stars) {
        val twinkle = 0.3f + 0.7f * ((phase + star.phase) % 1f)
        drawRect(
            Color.White.copy(alpha = twinkle),
            topLeft = Offset(star.x * size.width, star.y * size.height),
            size = androidx.compose.ui.geometry.Size(star.size.dp.toPx(), star.size.dp.toPx()),
        )
    }
}

private fun DrawScope.drawMoon() {
    val px = 6.dp.toPx()
    val moonX = size.width - 28 * px
    val moonY = 8 * px
    // full block body
    for (row in moonShape.indices) {
        for (col in moonShape[row].indices) {
            when (moonShape[row][col]) {
                1 -> drawRect(MoonColor, topLeft = Offset(moonX + col * px, moonY + row * px), size = androidx.compose.ui.geometry.Size(px, px))
                2 -> drawRect(MoonDark, topLeft = Offset(moonX + col * px, moonY + row * px), size = androidx.compose.ui.geometry.Size(px, px))
            }
        }
    }
}

private val moonShape = arrayOf(
    intArrayOf(0, 0, 0, 1, 1, 1, 1, 0, 0),
    intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 0),
    intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1),
    intArrayOf(1, 1, 1, 1, 2, 2, 2, 1, 1),
    intArrayOf(1, 1, 1, 1, 2, 2, 2, 1, 1),
    intArrayOf(1, 1, 1, 2, 2, 2, 1, 1, 1),
    intArrayOf(1, 1, 2, 2, 2, 1, 1, 1, 1),
    intArrayOf(1, 1, 2, 2, 1, 1, 1, 1, 1),
    intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 0),
    intArrayOf(0, 0, 1, 1, 1, 1, 1, 0, 0),
)

private fun DrawScope.drawGrass() {
    val px = 6.dp.toPx()
    val grassTop = size.height - 6 * px
    drawRect(GrassColor, topLeft = Offset(0f, grassTop), size = androidx.compose.ui.geometry.Size(size.width, 6 * px))
    // pixel grass blades on the horizon
    var x = 0f
    var i = 0
    while (x < size.width) {
        val bladeHeight = if (i % 3 == 0) 2 * px else px
        drawRect(
            GrassLight,
            topLeft = Offset(x, grassTop - bladeHeight),
            size = androidx.compose.ui.geometry.Size(px, bladeHeight),
        )
        x += px * 2
        i++
    }
}

private fun DrawScope.drawCat(connected: Boolean, shieldAngle: Float, zzzPhase: Float, width: Float, height: Float) {
    val px = 6.dp.toPx()
    val catCenterX = width / 2f
    val catBottomY = height - 8 * px

    if (connected) {
        drawShield(catCenterX, catBottomY - 10 * px, 12 * px, shieldAngle)
    }
    drawCatPixels(catCenterX, catBottomY, px, connected)

    if (!connected) {
        drawZzz(catCenterX + 12 * px, catBottomY - 20 * px, zzzPhase, px)
    }
}

private fun DrawScope.drawCatPixels(cx: Float, bottomY: Float, px: Float, awake: Boolean) {
    // 16x12 pixel cat grid, curled when sleeping, sitting with open eyes when awake
    val grid = if (awake) catAwake else catSleeping
    val w = grid[0].size * px
    val h = grid.size * px
    val originX = cx - w / 2f
    val originY = bottomY - h
    for (row in grid.indices) {
        for (col in grid[row].indices) {
            val color = when (grid[row][col]) {
                1 -> CatBody
                2 -> CatBodyDark
                3 -> if (awake) Emerald else CatBodyDark
                else -> null
            } ?: continue
            drawRect(
                color,
                topLeft = Offset(originX + col * px, originY + row * px),
                size = androidx.compose.ui.geometry.Size(px, px),
            )
        }
    }
}

private val catSleeping = arrayOf(
    intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 2, 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0),
    intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0),
    intArrayOf(1, 1, 2, 1, 1, 1, 1, 1, 1, 1, 1, 2, 1, 1, 1, 0),
    intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0),
    intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0),
    intArrayOf(0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0),
    intArrayOf(0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0),
)

private val catAwake = arrayOf(
    intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 1, 0, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 1, 0, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 3, 1, 3, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 0, 1, 2, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 1, 1, 2, 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 1, 1, 2, 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0),
    intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0),
)

private fun DrawScope.drawShield(cx: Float, cy: Float, radius: Float, angle: Float) {
    val segments = 8
    for (i in 0 until segments) {
        val a = Math.toRadians(((angle + i * (360f / segments)) % 360f).toDouble())
        val px = cx + (radius * cos(a)).toFloat()
        val py = cy + (radius * sin(a)).toFloat()
        drawRect(
            ShieldColor.copy(alpha = 0.85f),
            topLeft = Offset(px - 3.dp.toPx() / 2, py - 3.dp.toPx() / 2),
            size = androidx.compose.ui.geometry.Size(3.dp.toPx(), 3.dp.toPx()),
        )
        // orbit trail
        val trailA = Math.toRadians(((angle + i * (360f / segments)) - 14f).toDouble())
        drawRect(
            EmeraldDim.copy(alpha = 0.4f),
            topLeft = Offset(
                cx + (radius * cos(trailA)).toFloat() - 2.dp.toPx() / 2,
                cy + (radius * sin(trailA)).toFloat() - 2.dp.toPx() / 2,
            ),
            size = androidx.compose.ui.geometry.Size(2.dp.toPx(), 2.dp.toPx()),
        )
    }
    // faint ring
    val ring = 20
    for (i in 0 until ring) {
        val a = Math.toRadians((i * (360f / ring)).toDouble())
        drawRect(
            EmeraldDim.copy(alpha = 0.25f),
            topLeft = Offset(
                cx + (radius * cos(a)).toFloat() - 1.dp.toPx() / 2,
                cy + (radius * sin(a)).toFloat() - 1.dp.toPx() / 2,
            ),
            size = androidx.compose.ui.geometry.Size(1.dp.toPx(), 1.dp.toPx()),
        )
    }
}

private fun DrawScope.drawZzz(x: Float, y: Float, phase: Float, px: Float) {
    val letters = listOf(zzzZ, zzzZ, zzzZ)
    val floatOffset = (phase * 3 * px)
    val alpha = if (phase < 0.5f) 0.9f else 0.9f - (phase - 0.5f) * 1.8f
    var letterX = x
    letters.forEachIndexed { index, shape ->
        val scale = 1f + index * 0.35f
        drawZShape(
            shape,
            letterX,
            y - floatOffset - index * 5 * px,
            px * scale,
            Color.White.copy(alpha = alpha.coerceIn(0f, 1f)),
        )
        letterX += shape[0].size * px * scale + px
    }
}

private fun DrawScope.drawZShape(shape: Array<IntArray>, originX: Float, originY: Float, px: Float, color: Color) {
    for (row in shape.indices) {
        for (col in shape[row].indices) {
            if (shape[row][col] == 1) {
                drawRect(
                    color,
                    topLeft = Offset(originX + col * px, originY + row * px),
                    size = androidx.compose.ui.geometry.Size(px, px),
                )
            }
        }
    }
}

private val zzzZ = arrayOf(
    intArrayOf(1, 1, 1, 1),
    intArrayOf(0, 0, 1, 0),
    intArrayOf(0, 1, 0, 0),
    intArrayOf(1, 1, 1, 1),
)
