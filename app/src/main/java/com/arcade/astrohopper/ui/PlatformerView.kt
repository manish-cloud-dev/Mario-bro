package com.arcade.astrohopper.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.arcade.astrohopper.audio.RetroSoundEngine
import com.arcade.astrohopper.model.*
import com.arcade.astrohopper.world.LevelMap
import com.arcade.astrohopper.world.StageRepository
import com.arcade.astrohopper.world.TileType

class PlatformerView(context: Context, val onExit: () -> Unit = {}) : View(context) {
    val sound = RetroSoundEngine()
    val renderer = GameRenderer()
    val worldPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Fixed 14-tile (672px) virtual height so tiles/sprites are large & secret room stays hidden
    val virtualHeight = 14f * 48f
    var worldScale = 1f
    var virtualWidth = 1280f

    var screenState: ScreenState = ScreenState.START_MENU
    var state: ScreenState
        get() = screenState
        set(value) { screenState = value }

    var stageIdx = 0
    var level = LevelMap(StageRepository.stages[0])
    val player = Player()
    val enemies = mutableListOf<Enemy>()
    val items = mutableListOf<PowerUpItem>()
    val fireballs = mutableListOf<Fireball>()
    val platforms = mutableListOf<MovingPlatform>()
    val worldCoins = mutableListOf<RectF>()

    var score = 0
    var coins = 0
    var lives = 3
    var camX = 0f
    var camY = 0f
    var worldTime = 0f
    private var lastFrameNs = System.nanoTime()

    private val physics = PhysicsController(this)
    private val hud = HudOverlay(this)

    init { loadStage(0) }

    fun loadStage(idx: Int) {
        stageIdx = idx.coerceIn(0, StageRepository.stages.lastIndex)
        level = LevelMap(StageRepository.stages[stageIdx])
        enemies.clear(); items.clear(); fireballs.clear(); platforms.clear(); worldCoins.clear()
        player.x = 96f; player.y = 8 * 48f; player.vx = 0f; player.vy = 0f; player.ridingPlatform = null
        camX = 0f; camY = 0f

        for (r in 0 until level.rows) {
            for (c in 0 until level.cols) {
                val ch = level.config.gridRows[r].getOrElse(c) { '.' }
                val wx = c * 48f; val wy = r * 48f
                when (ch) {
                    'E' -> enemies.add(Enemy(wx, wy + 10f, EnemyType.WALKER_BOT))
                    'S' -> enemies.add(Enemy(wx, wy + 10f, EnemyType.SHELL_TROOPER))
                    'K' -> enemies.add(Enemy(wx, wy - 36f, EnemyType.LAVA_BOSS, vx = -70f))
                    'M' -> platforms.add(MovingPlatform(wx, wy, 120f, 20f, wx - 72f, wx + 120f, 85f))
                    'C' -> worldCoins.add(RectF(wx + 12f, wy + 12f, wx + 36f, wy + 36f))
                }
            }
        }
    }

    fun awardCoin(amount: Int = 1) {
        coins += amount; score += 100 * amount
        if (coins >= 100) {
            coins -= 100; lives = (lives + 1).coerceAtMost(5); sound.playPowerUp()
        } else sound.playCoin()
    }

    fun hurtPlayer() {
        if (player.invulnTimer > 0f || player.isStarActive) return
        if (player.power != PowerState.SMALL) {
            player.power = PowerState.SMALL; player.hasJetpack = false
            player.invulnTimer = 1.8f; sound.playWarpPipe(); return
        }
        lives = (lives - 1).coerceAtLeast(0); sound.playBossRoar()
        if (lives <= 0) screenState = ScreenState.GAME_OVER
        else { player.invulnTimer = 2.0f; loadStage(stageIdx) }
    }

    fun resetNewRun() {
        lives = 3; score = 0; coins = 0
        player.power = PowerState.SMALL; player.hasJetpack = false; player.starTimer = 0f
        loadStage(0); screenState = ScreenState.PLAYING
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        worldScale = (h / virtualHeight).coerceAtLeast(0.5f)
        virtualWidth = w / worldScale
        hud.layoutButtons(w.toFloat(), h.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
        lastFrameNs = now
        if (screenState == ScreenState.PLAYING) {
            worldTime += dt
            physics.update(dt, hud.joyX, hud.joyY > 0.55f, hud.jumpHeld)
        }
        renderer.drawParallaxBackground(canvas, width.toFloat(), height.toFloat(), camX, worldTime, level.config)

        canvas.save()
        canvas.scale(worldScale, worldScale)
        canvas.translate(-camX, -camY)
        val startRow = if (player.y >= 16 * 48f) 16 else 0
        val endRow = if (player.y >= 16 * 48f) level.rows - 1 else 13
        for (r in startRow..endRow) for (c in 0 until level.cols) {
            val t = level.getTile(c, r)
            if (t != TileType.EMPTY) renderer.drawTile(canvas, t, c * 48f, r * 48f, 48f, worldTime, level.config)
        }
        platforms.forEach { worldPaint.color = 0xFFFFB300.toInt(); canvas.drawRoundRect(it.x, it.y, it.x + it.width, it.y + it.height, 6f, 6f, worldPaint) }
        worldCoins.forEach { worldPaint.color = 0xFFFFD600.toInt(); canvas.drawOval(it, worldPaint) }
        items.forEach { renderer.drawPowerUp(canvas, it, worldTime) }
        enemies.forEach { renderer.drawEnemy(canvas, it, worldTime) }
        fireballs.filter { it.active }.forEach {
            worldPaint.color = if (it.fromBoss) 0xFFFF1744.toInt() else 0xFFFF9100.toInt()
            canvas.drawCircle(it.x, it.y, if (it.fromBoss) 13f else 8f, worldPaint)
        }
        renderer.drawPlayer(canvas, player, worldTime)
        canvas.restore()

        hud.draw(canvas, width.toFloat(), height.toFloat())
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean =
        hud.handleTouch(event, onJump = { physics.triggerJump() }, onFire = { physics.shootFireball() })
}
