package com.arcade.astrohopper.ui

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import com.arcade.astrohopper.audio.RetroSoundEngine
import com.arcade.astrohopper.model.*
import com.arcade.astrohopper.world.*
import kotlin.math.abs

class PlatformerView(context: Context, private val onExit: () -> Unit) : View(context) {
    private val sound = RetroSoundEngine()
    private val renderer = GameRenderer()
    private val uiPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var state = ScreenState.START_MENU
    private var stageIdx = 0
    private var level = LevelMap(StageRepository.stages[0])
    private val player = Player()
    private val enemies = mutableListOf<Enemy>()
    private val items = mutableListOf<PowerUpItem>()
    private val fireballs = mutableListOf<Fireball>()
    private val platforms = mutableListOf<MovingPlatform>()
    private val popCoins = mutableListOf<PopCoin>()
    private val worldCoins = mutableListOf<RectF>()

    private var score = 0
    private var coins = 0
    private var lives = 3
    private var camX = 0f
    private var camY = 0f
    private var worldTime = 0f
    private var lastFrameNs = System.nanoTime()

    // Multi-touch HUD states
    private var leftHeld = false
    private var rightHeld = false
    private var downHeld = false
    private var jumpHeld = false

    private val btnLeft = RectF()
    private val btnRight = RectF()
    private val btnDown = RectF()
    private val btnJump = RectF()
    private val btnFire = RectF()
    private val btnPause = RectF()

    init { loadStage(0) }

    private fun loadStage(idx: Int) {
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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val pad = 24f; val sz = 78f
        btnLeft.set(pad, h - pad - sz, pad + sz, h - pad)
        btnDown.set(pad + sz + 14f, h - pad - sz, pad + sz * 2 + 14f, h - pad)
        btnRight.set(pad + sz * 2 + 28f, h - pad - sz, pad + sz * 3 + 28f, h - pad)
        btnJump.set(w - pad - sz, h - pad - sz, w - pad, h - pad)
        btnFire.set(w - pad - sz * 2 - 16f, h - pad - sz, w - pad - sz - 16f, h - pad)
        btnPause.set(w - 110f, 20f, w - 24f, 68f)
    }

    private fun triggerJump() {
        if (player.onGround || player.coyoteTimer > 0f) {
            player.vy = -760f
            player.onGround = false
            player.coyoteTimer = 0f
            player.ridingPlatform = null
            sound.playJump()
        } else if (player.hasJetpack && player.jetpackFuel > 0f) {
            player.vy = -540f
            player.jetpackFuel = (player.jetpackFuel - 0.35f).coerceAtLeast(0f)
            sound.playFireball()
        }
    }

    private fun shootFireball() {
        if (player.power != PowerState.FIRE) return
        val dir = if (player.facingRight) 1f else -1f
        fireballs.add(Fireball(player.x + player.width * 0.5f, player.y + 22f, dir * 480f, 60f))
        sound.playFireball()
    }
    private fun update(dt: Float) {
        if (state != ScreenState.PLAYING) return
        worldTime += dt
        if (player.invulnTimer > 0f) player.invulnTimer -= dt
        if (player.starTimer > 0f) player.starTimer -= dt
        if (player.onGround && player.hasJetpack) player.jetpackFuel = 1f

        // Moving platforms & exact deltaX carry
        platforms.forEach { p ->
            val oldX = p.x
            p.x += p.speed * p.dir * dt
            if (p.x > p.endX) { p.x = p.endX; p.dir = -1f }
            if (p.x < p.startX) { p.x = p.startX; p.dir = 1f }
            p.deltaX = p.x - oldX
        }
        player.ridingPlatform?.let { player.x += it.deltaX }

        // Horizontal movement & Secret Warp Pipe (▼) check
        val speed = if (player.isStarActive) 340f else 260f
        player.vx = when {
            leftHeld -> { player.facingRight = false; -speed }
            rightHeld -> { player.facingRight = true; speed }
            else -> 0f
        }
        if (downHeld && player.onGround) {
            val col = ((player.x + player.width * 0.5f) / 48f).toInt()
            val row = ((player.y + player.height + 4f) / 48f).toInt()
            level.config.warpPipes.firstOrNull {
                abs(it.entryCol - col) <= 1 && it.entryRow == row
            }?.let { pipe ->
                player.x = pipe.destX; player.y = pipe.destY; player.vy = 0f
                sound.playWarpPipe()
            }
        }

        // Gravity & variable jump cut
        val grav = if (!jumpHeld && player.vy < -220f) 2400f else 1550f
        player.vy = (player.vy + grav * dt).coerceAtMost(920f)
        moveAndCollidePlayer(dt)

        // Collect coins & power-ups
        val pRect = RectF(player.x, player.y, player.x + player.width, player.y + player.height)
        worldCoins.removeAll { c ->
            if (RectF.intersects(pRect, c)) { coins++; score += 100; sound.playCoin(); true } else false
        }
        items.forEach { it ->
            if (it.collected) return@forEach
            if (it.emerging) {
                it.y -= 60f * dt; if (it.y <= it.emergeY) it.emerging = false
            } else {
                it.x += it.vx * dt
            }
            if (RectF.intersects(pRect, RectF(it.x, it.y, it.x + 36f, it.y + 36f))) {
                it.collected = true; score += 500; sound.playPowerUp()
                when (it.type) {
                    ItemType.MUSHROOM -> if (player.power == PowerState.SMALL) player.power = PowerState.SUPER
                    ItemType.FIRE_FLOWER -> player.power = PowerState.FIRE
                    ItemType.STAR_POWER -> player.starTimer = 9f
                    ItemType.JETPACK -> { player.hasJetpack = true; player.jetpackFuel = 1f }
                }
            }
        }

        // Enemies & Lava Boss AI
        enemies.forEach { e ->
            if (!e.alive) { e.squishedTimer -= dt; return@forEach }
            e.x += e.vx * dt
            if (abs(e.x - e.homeX) > 140f) e.vx = -e.vx
            if (e.type == EnemyType.LAVA_BOSS) {
                e.attackCooldown -= dt
                if (e.attackCooldown <= 0f) {
                    e.attackCooldown = 2.1f
                    val dir = if (player.x < e.x) -1f else 1f
                    fireballs.add(Fireball(e.x + 20f, e.y + 34f, dir * 320f, 0f, fromBoss = true))
                    sound.playBossRoar()
                }
            }
            val eRect = RectF(e.x, e.y, e.x + e.width, e.y + e.height)
            if (RectF.intersects(pRect, eRect)) {
                if (player.isStarActive || (player.vy > 0f && player.y + player.height - 14f < e.y + 18f)) {
                    player.vy = -520f; e.hp--; sound.playStomp()
                    if (e.hp <= 0) { e.alive = false; e.squishedTimer = 0.35f; score += 400 }
                } else if (player.invulnTimer <= 0f) {
                    hurtPlayer()
                }
            }
        }

        // Fireballs (Player & Boss)
        fireballs.forEach { f ->
            if (!f.active) return@forEach
            f.x += f.vx * dt; f.life -= dt; if (f.life <= 0f) f.active = false
            val fRect = RectF(f.x - 8f, f.y - 8f, f.x + 8f, f.y + 8f)
            if (f.fromBoss && RectF.intersects(pRect, fRect) && !player.isStarActive && player.invulnTimer <= 0f) {
                f.active = false; hurtPlayer()
            } else if (!f.fromBoss) {
                enemies.firstOrNull { it.alive && RectF.intersects(fRect, RectF(it.x, it.y, it.x + it.width, it.y + it.height)) }?.let {
                    f.active = false; it.hp--; sound.playStomp()
                    if (it.hp <= 0) { it.alive = false; score += 400 }
                }
            }
        }

        // Camera tracking (switches smoothly to subterranean room when Y > 15 tiles)
        camX = (player.x - width * 0.35f).coerceIn(0f, (level.cols * 48f - width).coerceAtLeast(0f))
        camY = if (player.y > 15 * 48f) 15 * 48f else 0f
    }

    private fun moveAndCollidePlayer(dt: Float) {
        player.x += player.vx * dt
        player.y += player.vy * dt
        player.onGround = false; player.ridingPlatform = null
        val c0 = (player.x / 48f).toInt(); val c1 = ((player.x + player.width) / 48f).toInt()
        val rTop = (player.y / 48f).toInt(); val rBot = ((player.y + player.height) / 48f).toInt()

        for (r in rTop..rBot) for (c in c0..c1) {
            val t = level.getTile(c, r)
            if (t == TileType.LAVA && !player.isStarActive) { hurtPlayer(); return }
            if (t == TileType.FLAG_POLE) {
                sound.playStageClear()
                state = if (stageIdx < StageRepository.stages.lastIndex) ScreenState.STAGE_CLEAR else ScreenState.VICTORY_ALL
                return
            }
            if (t.solid) {
                if (player.vy >= 0f && player.y + player.height - player.vy * dt <= r * 48f + 10f) {
                    player.y = r * 48f - player.height; player.vy = 0f; player.onGround = true; player.coyoteTimer = 0.1f
                } else if (player.vy < 0f && player.y - player.vy * dt >= (r + 1) * 48f - 10f) {
                    player.y = (r + 1) * 48f; player.vy = 40f; hitBlock(c, r, t)
                }
            }
        }
        platforms.forEach { p ->
            if (player.vy >= 0f && player.x + player.width > p.x && player.x < p.x + p.width &&
                player.y + player.height in p.y..(p.y + 18f)) {
                player.y = p.y - player.height; player.vy = 0f; player.onGround = true; player.ridingPlatform = p
            }
        }
        if (player.y in (14 * 48f)..(16.5f * 48f)) hurtPlayer() // Main surface pitfall
    }

    private fun hitBlock(c: Int, r: Int, t: TileType) {
        val wx = c * 48f + 6f; val wy = r * 48f
        when (t) {
            TileType.Q_COIN -> { coins++; score += 100; sound.playCoin(); level.setTile(c, r, TileType.USED_BLOCK) }
            TileType.Q_POWER -> {
                val type = if (player.power == PowerState.SMALL) ItemType.MUSHROOM else ItemType.FIRE_FLOWER
                items.add(PowerUpItem(wx, wy, type)); sound.playPowerUp(); level.setTile(c, r, TileType.USED_BLOCK)
            }
            TileType.Q_STAR -> { items.add(PowerUpItem(wx, wy, ItemType.STAR_POWER)); sound.playPowerUp(); level.setTile(c, r, TileType.USED_BLOCK) }
            TileType.Q_JETPACK -> { items.add(PowerUpItem(wx, wy, ItemType.JETPACK)); sound.playPowerUp(); level.setTile(c, r, TileType.USED_BLOCK) }
            TileType.BRICK -> if (player.power != PowerState.SMALL) { level.setTile(c, r, TileType.EMPTY); sound.playStomp() }
            else -> Unit
        }
    }

    private fun hurtPlayer() {
        if (player.power != PowerState.SMALL) { player.power = PowerState.SMALL; player.invulnTimer = 1.6f; sound.playWarpPipe(); return }
        lives--; sound.playBossRoar()
        if (lives <= 0) state = ScreenState.GAME_OVER else loadStage(stageIdx)
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
        lastFrameNs = now
        update(dt)

        renderer.drawParallaxBackground(canvas, width.toFloat(), height.toFloat(), camX, worldTime, level.config)
        canvas.save(); canvas.translate(-camX, -camY)
        for (r in 0 until level.rows) for (c in 0 until level.cols) {
            val t = level.getTile(c, r)
            if (t != TileType.EMPTY) renderer.drawTile(canvas, t, c * 48f, r * 48f, 48f, worldTime, level.config)
        }
        platforms.forEach { uiPaint.color = 0xFFFFB300.toInt(); canvas.drawRoundRect(it.x, it.y, it.x + it.width, it.y + it.height, 6f, 6f, uiPaint) }
        worldCoins.forEach { uiPaint.color = 0xFFFFD600.toInt(); canvas.drawOval(it, uiPaint) }
        items.forEach { renderer.drawPowerUp(canvas, it, worldTime) }
        enemies.forEach { renderer.drawEnemy(canvas, it, worldTime) }
        fireballs.filter { it.active }.forEach {
            uiPaint.color = if (it.fromBoss) 0xFFFF1744.toInt() else 0xFFFF9100.toInt()
            canvas.drawCircle(it.x, it.y, if (it.fromBoss) 13f else 8f, uiPaint)
        }
        renderer.drawPlayer(canvas, player, worldTime)
        canvas.restore()

        drawHud(canvas)
        postInvalidateOnAnimation()
    }

    private fun drawHud(c: Canvas) {
        uiPaint.color = Color.WHITE; uiPaint.textSize = 26f; uiPaint.typeface = Typeface.DEFAULT_BOLD
        c.drawText("WORLD ${level.config.id}  SCORE $score  COINS $coins  LIVES $lives", 28f, 44f, uiPaint)
        val btns = listOf(btnLeft to "◀", btnDown to "▼", btnRight to "▶", btnFire to "🔥", btnJump to "▲")
        btns.forEach { (rect, label) ->
            uiPaint.color = 0x66000000; c.drawRoundRect(rect, 16f, 16f, uiPaint)
uiPaint.color = Color.WHITE; c.drawText(label, rect.centerX() - 12f, rect.centerY() + 10f, uiPaint)
}
if (state != ScreenState.PLAYING) {
uiPaint.color = 0xAA000000.toInt(); c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), uiPaint)
uiPaint.color = Color.WHITE; uiPaint.textSize = 42f
val title = when (state) {
ScreenState.START_MENU -> "SUPER ASTRO HOPPER — TAP TO START"
ScreenState.STAGE_CLEAR -> "STAGE CLEAR! — TAP FOR NEXT WORLD"
ScreenState.VICTORY_ALL -> "LAVA BOSS DEFEATED! YOU WIN!"
ScreenState.GAME_OVER -> "GAME OVER — TAP TO RETRY"
else -> "PAUSED — TAP TO RESUME"
}
c.drawText(title, width * 0.16f, height * 0.5f, uiPaint)
}
}
override fun onTouchEvent(event: MotionEvent): Boolean {
if (state != ScreenState.PLAYING && event.actionMasked == MotionEvent.ACTION_DOWN) {
when (state) {
ScreenState.STAGE_CLEAR -> { loadStage(stageIdx + 1); state = ScreenState.PLAYING }
ScreenState.GAME_OVER, ScreenState.VICTORY_ALL -> { lives = 3; score = 0; coins = 0; loadStage(0); state = ScreenState.PLAYING }
else -> state = ScreenState.PLAYING
}
return true
}
leftHeld = false; rightHeld = false; downHeld = false; jumpHeld = false
for (i in 0 until event.pointerCount) {
if (event.actionMasked == MotionEvent.ACTION_UP && i == event.actionIndex) continue
val x = event.getX(i); val y = event.getY(i)
when {
btnLeft.contains(x, y) -> leftHeld = true
btnRight.contains(x, y) -> rightHeld = true
btnDown.contains(x, y) -> downHeld = true
btnJump.contains(x, y) -> { jumpHeld = true; if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) triggerJump() }
btnFire.contains(x, y) -> if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) shootFireball()
btnPause.contains(x, y) -> if (event.actionMasked == MotionEvent.ACTION_DOWN) state = ScreenState.PAUSED
}
}
return true
}
}
