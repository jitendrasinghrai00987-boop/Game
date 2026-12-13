package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.ObsidianAbyss
import com.example.ui.theme.TacticalAmber
import com.example.viewmodel.GameDebriefState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    GAME_OVER
}

private enum class EnemyKind {
    SCOUTER,
    CRUISER,
    SWARM_ORB
}

private data class EnemyEntity(
    val id: Long,
    var angleRad: Float,
    var normDist: Float, // 1.0 = perimeter, 0.0 = center core
    var speed: Float,
    var hp: Int,
    val maxHp: Int,
    val kind: EnemyKind,
    val spiralSign: Float = 1f
)

private data class BoltEntity(
    var angleRad: Float,
    var normDist: Float,
    val speed: Float = 1.45f
)

private data class ParticleBurst(
    var normX: Float, // normalized -1..1 from center
    var normY: Float,
    val vx: Float,
    val vy: Float,
    var life: Float,
    val color: Color
)

@Composable
fun AegisGameScreen(
    highScore: Int,
    bestWave: Int,
    debriefState: GameDebriefState,
    onRecordResult: (score: Int, wave: Int, neutralized: Int) -> Unit,
    onRequestDebrief: (score: Int, wave: Int, neutralized: Int) -> Unit,
    onResetDebrief: () -> Unit,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableStateOf(GamePhase.READY) }
    var score by remember { mutableIntStateOf(0) }
    var wave by remember { mutableIntStateOf(1) }
    var coreHp by remember { mutableIntStateOf(3) }
    var combo by remember { mutableIntStateOf(0) }
    var neutralizedCount by remember { mutableIntStateOf(0) }
    var empCharge by remember { mutableFloatStateOf(0f) } // 0f..1f
    var empWaveRadius by remember { mutableFloatStateOf(-1f) }
    var aimAngleRad by remember { mutableFloatStateOf(-PI.toFloat() / 2f) }
    var hitFlash by remember { mutableFloatStateOf(0f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val enemies = remember { mutableStateListOf<EnemyEntity>() }
    val bolts = remember { mutableStateListOf<BoltEntity>() }
    val particles = remember { mutableStateListOf<ParticleBurst>() }

    fun spawnParticles(normX: Float, normY: Float, color: Color, count: Int = 8) {
        repeat(count) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 0.25f + Random.nextFloat() * 0.55f
            particles.add(
                ParticleBurst(
                    normX = normX,
                    normY = normY,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd,
                    life = 1f,
                    color = color
                )
            )
        }
    }

    fun resetAndStart() {
        enemies.clear()
        bolts.clear()
        particles.clear()
        score = 0
        wave = 1
        coreHp = 3
        combo = 0
        neutralizedCount = 0
        empCharge = 0.2f
        empWaveRadius = -1f
        hitFlash = 0f
        onResetDebrief()
        phase = GamePhase.PLAYING
    }

    fun triggerEmp() {
        if (phase != GamePhase.PLAYING || empCharge < 1f) return
        empCharge = 0f
        empWaveRadius = 0.08f
        val cleared = enemies.size
        enemies.forEach { enemy ->
            spawnParticles(
                normX = enemy.normDist * cos(enemy.angleRad),
                normY = enemy.normDist * sin(enemy.angleRad),
                color = TacticalAmber,
                count = 10
            )
        }
        enemies.clear()
        if (cleared > 0) {
            neutralizedCount += cleared
            combo += cleared
            score += cleared * 30 * (1 + combo / 6)
            wave = 1 + (neutralizedCount / 10)
        }
    }

    // Main 60fps simulation loop
    LaunchedEffect(phase) {
        if (phase != GamePhase.PLAYING) return@LaunchedEffect
        var lastFrameMs = 0L
        var fireCooldown = 0f
        var spawnCooldown = 0.4f
        var nextEntityId = 1L

        while (phase == GamePhase.PLAYING) {
            withFrameMillis { frameMs ->
                if (lastFrameMs == 0L) {
                    lastFrameMs = frameMs
                    return@withFrameMillis
                }
                val dt = ((frameMs - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
                lastFrameMs = frameMs

                if (hitFlash > 0f) {
                    hitFlash = (hitFlash - dt * 2.5f).coerceAtLeast(0f)
                }

                // Expand EMP shockwave ring visually
                if (empWaveRadius >= 0f) {
                    empWaveRadius += dt * 1.9f
                    if (empWaveRadius > 1.15f) {
                        empWaveRadius = -1f
                    }
                }

                // Auto-fire plasma bolts along aim vector
                val fireInterval = (0.24f - (combo.coerceAtMost(10) * 0.008f))
                fireCooldown -= dt
                if (fireCooldown <= 0f) {
                    fireCooldown = fireInterval
                    bolts.add(BoltEntity(angleRad = aimAngleRad, normDist = 0.22f))
                }

                // Spawn enemies scaled by wave
                spawnCooldown -= dt
                if (spawnCooldown <= 0f) {
                    val baseRate = (1.35f - (wave - 1) * 0.09f).coerceAtLeast(0.45f)
                    spawnCooldown = baseRate * (0.8f + Random.nextFloat() * 0.4f)

                    val roll = Random.nextFloat()
                    val kind = when {
                        wave >= 2 && roll < 0.26f -> EnemyKind.CRUISER
                        wave >= 3 && roll < 0.50f -> EnemyKind.SWARM_ORB
                        else -> EnemyKind.SCOUTER
                    }
                    val speed = when (kind) {
                        EnemyKind.SCOUTER -> 0.24f + wave * 0.018f
                        EnemyKind.CRUISER -> 0.16f + wave * 0.012f
                        EnemyKind.SWARM_ORB -> 0.21f + wave * 0.015f
                    }
                    val hp = if (kind == EnemyKind.CRUISER) 2 else 1
                    enemies.add(
                        EnemyEntity(
                            id = nextEntityId++,
                            angleRad = Random.nextFloat() * 2f * PI.toFloat(),
                            normDist = 1.02f,
                            speed = speed,
                            hp = hp,
                            maxHp = hp,
                            kind = kind,
                            spiralSign = if (Random.nextBoolean()) 1f else -1f
                        )
                    )
                }

                // Advance bolts
                val boltIter = bolts.listIterator()
                while (boltIter.hasNext()) {
                    val b = boltIter.next()
                    b.normDist += b.speed * dt
                    if (b.normDist > 1.08f) {
                        boltIter.remove()
                    }
                }

                // Advance particles
                val pIter = particles.listIterator()
                while (pIter.hasNext()) {
                    val p = pIter.next()
                    p.normX += p.vx * dt
                    p.normY += p.vy * dt
                    p.life -= dt * 2.2f
                    if (p.life <= 0f) pIter.remove()
                }

                // Advance enemies & check collisions
                val shieldRadius = 0.24f
                val shieldHalfArcRad = (38f * PI / 180.0).toFloat()

                val eIter = enemies.listIterator()
                while (eIter.hasNext()) {
                    val e = eIter.next()
                    e.normDist -= e.speed * dt
                    if (e.kind == EnemyKind.SWARM_ORB) {
                        e.angleRad += e.spiralSign * 0.75f * dt
                    }

                    val ex = e.normDist * cos(e.angleRad)
                    val ey = e.normDist * sin(e.angleRad)

                    // Check bolt collisions
                    var destroyed = false
                    val bCheck = bolts.listIterator()
                    while (bCheck.hasNext()) {
                        val b = bCheck.next()
                        val bx = b.normDist * cos(b.angleRad)
                        val by = b.normDist * sin(b.angleRad)
                        if (hypot(ex - bx, ey - by) < 0.075f) {
                            bCheck.remove()
                            e.hp -= 1
                            if (e.hp <= 0) {
                                destroyed = true
                                val pts = when (e.kind) {
                                    EnemyKind.SCOUTER -> 15
                                    EnemyKind.SWARM_ORB -> 25
                                    EnemyKind.CRUISER -> 40
                                }
                                combo += 1
                                neutralizedCount += 1
                                score += pts * (1 + combo / 8)
                                empCharge = (empCharge + 0.10f).coerceAtMost(1f)
                                wave = 1 + (neutralizedCount / 10)
                                spawnParticles(ex, ey, ArcCyan, 8)
                                eIter.remove()
                                break
                            } else {
                                spawnParticles(ex, ey, TacticalAmber, 4)
                            }
                        }
                    }
                    if (destroyed) continue

                    // Check shield arc deflection
                    if (e.normDist in (shieldRadius - 0.045f)..(shieldRadius + 0.045f)) {
                        val diff = abs(normalizeAngleDiff(e.angleRad, aimAngleRad))
                        if (diff <= shieldHalfArcRad) {
                            combo += 1
                            neutralizedCount += 1
                            score += 20 * (1 + combo / 8)
                            empCharge = (empCharge + 0.12f).coerceAtMost(1f)
                            wave = 1 + (neutralizedCount / 10)
                            spawnParticles(ex, ey, EmeraldOnline, 9)
                            eIter.remove()
                            continue
                        }
                    }

                    // Check core impact
                    if (e.normDist <= 0.11f) {
                        eIter.remove()
                        coreHp -= 1
                        combo = 0
                        hitFlash = 1f
                        spawnParticles(ex, ey, AlertCrimson, 14)
                        if (coreHp <= 0) {
                            phase = GamePhase.GAME_OVER
                            onRecordResult(score, wave, neutralizedCount)
                            break
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Game HUD Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "AEGIS CORE DEFENSE",
                                style = MaterialTheme.typography.titleMedium,
                                color = ArcCyan
                            )
                            Text(
                                text = "Wave $wave · Best ${maxOf(highScore, score)} (W${maxOf(bestWave, wave)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "$score",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TacticalAmber,
                                modifier = Modifier.testTag("game_score_text")
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            if (phase == GamePhase.PLAYING || phase == GamePhase.PAUSED) {
                                FilledTonalIconButton(
                                    onClick = {
                                        phase = if (phase == GamePhase.PLAYING) {
                                            GamePhase.PAUSED
                                        } else {
                                            GamePhase.PLAYING
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .testTag("game_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (phase == GamePhase.PLAYING) {
                                            Icons.Filled.Pause
                                        } else {
                                            Icons.Filled.PlayArrow
                                        },
                                        contentDescription = if (phase == GamePhase.PLAYING) "Pause game" else "Resume game"
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Core Integrity + Combo + EMP Meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Core Integrity",
                                tint = if (coreHp <= 1) AlertCrimson else EmeraldOnline,
                                modifier = Modifier.size(16.dp)
                            )
                            repeat(3) { idx ->
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (idx < coreHp) {
                                                if (coreHp == 1) AlertCrimson else EmeraldOnline
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            }
                                        )
                                )
                            }
                            if (combo >= 2) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "x${1 + combo / 8}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TacticalAmber
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.width(86.dp)) {
                                Text(
                                    text = if (empCharge >= 1f) "EMP READY" else "EMP ${(empCharge * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (empCharge >= 1f) TacticalAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LinearProgressIndicator(
                                    progress = { empCharge },
                                    color = if (empCharge >= 1f) TacticalAmber else ArcCyan,
                                    trackColor = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }

                            Button(
                                onClick = ::triggerEmp,
                                enabled = phase == GamePhase.PLAYING && empCharge >= 1f,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TacticalAmber,
                                    contentColor = ObsidianAbyss
                                ),
                                modifier = Modifier.testTag("game_emp_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = "Trigger EMP Pulse",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("EMP", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Holographic Arena Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(ObsidianAbyss)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("aegis_game_canvas")
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                val cx = canvasSize.width / 2f
                                val cy = canvasSize.height / 2f
                                aimAngleRad = atan2(change.position.y - cy, change.position.x - cx)
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val cx = canvasSize.width / 2f
                                val cy = canvasSize.height / 2f
                                aimAngleRad = atan2(offset.y - cy, offset.x - cx)
                            }
                        }
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val arenaR = (size.minDimension / 2f) * 0.92f

                    // Radar rings
                    for (ring in listOf(0.24f, 0.50f, 0.75f, 1.0f)) {
                        drawCircle(
                            color = ArcCyan.copy(alpha = if (ring == 1.0f) 0.25f else 0.10f),
                            radius = arenaR * ring,
                            center = center,
                            style = Stroke(width = if (ring == 1.0f) 2f else 1.2f)
                        )
                    }

                    // Crosshair axis lines
                    for (deg in 0 until 4) {
                        val a = (deg * 45f) * (PI / 180.0)
                        drawLine(
                            color = ArcCyan.copy(alpha = 0.08f),
                            start = Offset(
                                center.x - (arenaR * cos(a)).toFloat(),
                                center.y - (arenaR * sin(a)).toFloat()
                            ),
                            end = Offset(
                                center.x + (arenaR * cos(a)).toFloat(),
                                center.y + (arenaR * sin(a)).toFloat()
                            ),
                            strokeWidth = 1f
                        )
                    }

                    // Core damage flash aura
                    if (hitFlash > 0f) {
                        drawCircle(
                            color = AlertCrimson.copy(alpha = 0.25f * hitFlash),
                            radius = arenaR,
                            center = center
                        )
                    }

                    // EMP expanding shockwave
                    if (empWaveRadius >= 0f) {
                        drawCircle(
                            color = TacticalAmber.copy(alpha = (1f - empWaveRadius).coerceIn(0f, 1f)),
                            radius = arenaR * empWaveRadius,
                            center = center,
                            style = Stroke(width = 7f)
                        )
                    }

                    // Aim guide ray
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(ArcCyan.copy(alpha = 0.35f), Color.Transparent),
                            start = center,
                            end = Offset(
                                center.x + arenaR * 0.85f * cos(aimAngleRad),
                                center.y + arenaR * 0.85f * sin(aimAngleRad)
                            )
                        ),
                        start = center,
                        end = Offset(
                            center.x + arenaR * 0.85f * cos(aimAngleRad),
                            center.y + arenaR * 0.85f * sin(aimAngleRad)
                        ),
                        strokeWidth = 2f
                    )

                    // Directional Aegis Shield Arc
                    val shieldR = arenaR * 0.24f
                    val aimDeg = (aimAngleRad * 180f / PI.toFloat())
                    drawArc(
                        color = ArcCyan,
                        startAngle = aimDeg - 38f,
                        sweepAngle = 76f,
                        useCenter = false,
                        topLeft = Offset(center.x - shieldR, center.y - shieldR),
                        size = Size(shieldR * 2f, shieldR * 2f),
                        style = Stroke(width = 9f, cap = StrokeCap.Round)
                    )

                    // Central Arc Core
                    val coreColor = if (coreHp <= 1) AlertCrimson else ArcCyan
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(coreColor.copy(alpha = 0.7f), coreColor.copy(alpha = 0.1f), Color.Transparent),
                            center = center,
                            radius = arenaR * 0.14f
                        ),
                        radius = arenaR * 0.14f,
                        center = center
                    )
                    drawCircle(
                        color = coreColor,
                        radius = arenaR * 0.08f,
                        center = center
                    )

                    // Plasma bolts
                    bolts.forEach { bolt ->
                        val bx = center.x + arenaR * bolt.normDist * cos(bolt.angleRad)
                        val by = center.y + arenaR * bolt.normDist * sin(bolt.angleRad)
                        drawCircle(
                            color = Color.White,
                            radius = 5.5f,
                            center = Offset(bx, by)
                        )
                        drawCircle(
                            color = ArcCyan.copy(alpha = 0.65f),
                            radius = 10f,
                            center = Offset(bx, by)
                        )
                    }

                    // Enemies
                    enemies.forEach { e ->
                        val pos = Offset(
                            x = center.x + arenaR * e.normDist * cos(e.angleRad),
                            y = center.y + arenaR * e.normDist * sin(e.angleRad)
                        )
                        when (e.kind) {
                            EnemyKind.SCOUTER -> {
                                val r = 13f
                                rotate(degrees = (e.angleRad * 180f / PI.toFloat()), pivot = pos) {
                                    val path = Path().apply {
                                        moveTo(pos.x - r * 1.2f, pos.y)
                                        lineTo(pos.x, pos.y - r * 0.8f)
                                        lineTo(pos.x + r * 0.9f, pos.y)
                                        lineTo(pos.x, pos.y + r * 0.8f)
                                        close()
                                    }
                                    drawPath(path, color = AlertCrimson)
                                }
                            }
                            EnemyKind.CRUISER -> {
                                val r = 17f
                                drawCircle(
                                    color = if (e.hp > 1) TacticalAmber else AlertCrimson,
                                    radius = r,
                                    center = pos,
                                    style = Stroke(width = 4.5f)
                                )
                                drawCircle(
                                    color = TacticalAmber.copy(alpha = 0.45f),
                                    radius = r * 0.55f,
                                    center = pos
                                )
                            }
                            EnemyKind.SWARM_ORB -> {
                                drawCircle(
                                    color = ElectricCobalt,
                                    radius = 12f,
                                    center = pos
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 5f,
                                    center = pos
                                )
                            }
                        }
                    }

                    // Particles
                    particles.forEach { p ->
                        drawCircle(
                            color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                            radius = 4.5f * p.life.coerceAtLeast(0.2f),
                            center = Offset(
                                x = center.x + arenaR * p.normX,
                                y = center.y + arenaR * p.normY
                            )
                        )
                    }
                }

                // Ready / Paused / Game Over Overlays
                if (phase != GamePhase.PLAYING) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                        ),
                        border = BorderStroke(1.5.dp, ArcCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .padding(20.dp)
                            .widthIn(max = 360.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (phase) {
                                GamePhase.READY -> {
                                    Text(
                                        text = "HOLOGRAPHIC COMBAT SIM",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ArcCyan,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Drag or tap anywhere around the core to rotate your Aegis Shield and aim plasma bolts. Deflect threats to charge EMP Overdrive.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = ::resetAndStart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("start_game_button")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Initiate Simulation")
                                    }
                                }

                                GamePhase.PAUSED -> {
                                    Text(
                                        text = "SIMULATION PAUSED",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TacticalAmber
                                    )
                                    Button(
                                        onClick = { phase = GamePhase.PLAYING },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Resume")
                                    }
                                    OutlinedButton(
                                        onClick = ::resetAndStart,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Restart")
                                    }
                                }

                                GamePhase.GAME_OVER -> {
                                    Text(
                                        text = if (score > highScore && score > 0) {
                                            "NEW RECORD · CORE BREACHED"
                                        } else {
                                            "CORE BREACHED"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = AlertCrimson,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Score: $score  ·  Wave: $wave  ·  Neutralized: $neutralizedCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )

                                    // Gemini AI Tactical Debrief section
                                    when (debriefState) {
                                        GameDebriefState.Idle -> {
                                            OutlinedButton(
                                                onClick = {
                                                    onRequestDebrief(score, wave, neutralizedCount)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("request_debrief_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = ArcCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Ask Jarvis for Tactical Debrief")
                                            }
                                        }
                                        GameDebriefState.Loading -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = ArcCyan
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Analyzing combat telemetry...",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ArcCyan
                                                )
                                            }
                                        }
                                        is GameDebriefState.Ready -> {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                shape = MaterialTheme.shapes.small,
                                                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = debriefState.text,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                        is GameDebriefState.Error -> {
                                            Text(
                                                text = debriefState.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AlertCrimson,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = ::resetAndStart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("restart_game_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Play Again")
                                    }
                                }

                                GamePhase.PLAYING -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeAngleDiff(a: Float, b: Float): Float {
    var diff = (a - b) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    return diff
}
