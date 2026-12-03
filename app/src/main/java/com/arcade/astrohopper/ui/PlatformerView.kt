package com.arcade.astrohopper.ui

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import com.arcade.astrohopper.model.*
import com.arcade.astrohopper.world.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class PlatformerView(
    context: Context,
    private val onQuitRequested: () -> Unit
) : View(context) {

    var screenState = ScreenState.START_MENU
    private var stageIndex = 0
    private var level = LevelMap(StageRepository.stages[0])
    private val player = Player()

    private val powerUps = ArrayList<PowerUpItem>()
    private val fireballs = ArrayList<Fireball>()
    private val popCoins = ArrayList<PopCoin>()

    private var score = 0
    private var coins = 0
    private var stageTimer = 300f
    private var cameraX = 0f
    private var lastFrameNs = System.nanoTime()

    // Multi-touch control flags & rectangles
    private var leftHeld = false
    private var rightHeld = false
    private var jumpHeld = false

    private val leftBtn = RectF()
    private val rightBtn = RectF()
    private val jumpBtn = RectF()
    private val fireBtn = RectF()
    private val pauseBtn = RectF()

    private val modalPrimaryBtn = RectF()
    private val modalSecondaryBtn = RectF()
    private val modalQuitBtn = RectF()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    init {
        loadStage(0, resetStats = true)
    }

    fun loadStage(index: Int, resetStats: Boolean) {
        stageIndex = index.coerceIn(0, StageRepository.stages.lastIndex)
        level = LevelMap(StageRepository.stages[stageIndex])
        powerUps.clear()
        fireballs.clear()
        popCoins.clear()

        if (resetStats) {
            score = 0
            coins = 0
            player.powerState = PowerState.SMALL
        }
        player.x = 96f
        player.y = 320f
        player.vx = 0f
        player.vy = 0f
        player.onGround = false
        player.invulnTimer = 0f
        stageTimer = 300f
        cameraX = 0f
    }

    private fun updatePhysics(dt: Float) {
        if (screenState != ScreenState.PLAYING) return

        stageTimer -= dt
        if (stageTimer <= 0f) {
            screenState = ScreenState.GAME_OVER
            return
        }

        if (player.invulnTimer > 0f) player.invulnTimer -= dt

        // Horizontal acceleration & friction
        val targetVx = when {
            leftHeld && !rightHeld -> -290f
            rightHeld && !leftHeld -> 290f
            else -> 0f
        }
        player.vx += (targetVx - player.vx) * min(1f, dt * 14f)
        if (abs(player.vx) > 10f) {
            player.facingRight = player.vx > 0f
            player.animTimer += dt * 10f
        } else {
            player.animTimer = 0f
        }

        // Coyote time & variable jump height gravity
        if (player.onGround) player.coyoteTimer = 0.10f else player.coyoteTimer -= dt
        val gravity = if (player.vy < 0f && jumpHeld) 1150f else 1950f
        player.vy = (player.vy + gravity * dt).coerceAtMost(820f)

        // Move X & resolve tile collisions
        player.x = max(0f, player.x + player.vx * dt)
        resolveHorizontalCollision()

        // Move Y & resolve tile/platform collisions
        player.y += player.vy * dt
        player.onGround = false
        resolveVerticalCollision()

        // Pitfall check
        if (player.y > level.heightTiles * level.tileSize + 60f) {
            screenState = ScreenState.GAME_OVER
            return
        }

        // Flagpole goal check
        if (player.x + player.width >= level.flagX) {
            score += (stageTimer.toInt() * 10)
            screenState = if (stageIndex < StageRepository.stages.lastIndex) {
                ScreenState.STAGE_CLEAR
            } else {
                ScreenState.VICTORY_ALL
            }
            return
        }

        updateEntities(dt)
        val viewWorldW = width * (level.heightTiles * level.tileSize / height.coerceAtLeast(1).toFloat())
        val maxCam = max(0f, level.widthTiles * level.tileSize - viewWorldW)
        cameraX = (player.x - viewWorldW * 0.35f).coerceIn(0f, maxCam)
    }
    private fun resolveHorizontalCollision() {
        val ts = level.tileSize
        val topRow = (player.y / ts).toInt()
        val botRow = ((player.y + player.height - 2f) / ts).toInt()
        val leftCol = (player.x / ts).toInt()
        val rightCol = ((player.x + player.width) / ts).toInt()

        for (r in topRow..botRow) {
            if (player.vx > 0f && level.isSolid(rightCol, r)) {
                player.x = rightCol * ts - player.width - 0.1f
                player.vx = 0f
            } else if (player.vx < 0f && level.isSolid(leftCol, r)) {
                player.x = (leftCol + 1) * ts + 0.1f
                player.vx = 0f
            }
        }
    }

    private fun resolveVerticalCollision() {
        val ts = level.tileSize
        val leftCol = ((player.x + 4f) / ts).toInt()
        val rightCol = ((player.x + player.width - 4f) / ts).toInt()

        if (player.vy >= 0f) {
            val botRow = ((player.y + player.height) / ts).toInt()
            for (c in leftCol..rightCol) {
                if (level.isSolid(c, botRow)) {
                    player.y = botRow * ts - player.height
                    player.vy = 0f
                    player.onGround = true
                    break
                }
            }
            // Moving platforms landing check
            for (mp in level.movingPlatforms) {
                if (player.x + player.width > mp.x && player.x < mp.x + mp.width &&
                    player.y + player.height >= mp.y && player.y + player.height <= mp.y + 18f
                ) {
                    player.y = mp.y - player.height
                    player.vy = 0f
                    player.onGround = true
                }
            }
        } else {
            val topRow = (player.y / ts).toInt()
            for (c in leftCol..rightCol) {
                if (level.isSolid(c, topRow)) {
                    player.y = (topRow + 1) * ts + 0.1f
                    player.vy = 0f
                    handleBlockBump(c, topRow)
                    break
                }
            }
        }
    }

    private fun handleBlockBump(col: Int, row: Int) {
        val ts = level.tileSize
        when (level.getTile(col, row)) {
            TileType.QUESTION_COIN -> {
                level.tiles[row][col] = TileType.USED_BLOCK
                coins++
                score += 100
                popCoins.add(PopCoin(col * ts + 14f, row * ts - 12f))
            }
            TileType.QUESTION_POWER -> {
                level.tiles[row][col] = TileType.USED_BLOCK
                val kind = if (player.powerState == PowerState.SMALL) PowerUpKind.MUSHROOM else PowerUpKind.FIRE_FLOWER
                powerUps.add(PowerUpItem(kind, col * ts + 6f, (row - 1) * ts + 6f))
            }
            TileType.BRICK -> {
                if (player.powerState != PowerState.SMALL) {
                    level.tiles[row][col] = TileType.EMPTY
                    score += 50
                }
            }
            else -> {}
        }
    }

    private fun updateEntities(dt: Float) {
        val ts = level.tileSize

        // Moving Platforms
        for (mp in level.movingPlatforms) {
            mp.x += mp.vx * dt
            if (mp.x <= mp.minX || mp.x >= mp.maxX) mp.vx = -mp.vx
        }

        // Pop-up Coins
        popCoins.removeAll { it.life -= dt; it.y += it.vy * dt; it.vy += 1100f * dt; it.life <= 0f }

        // Power-Ups
        for (pu in powerUps) {
            if (!pu.active) continue
            if (pu.kind == PowerUpKind.MUSHROOM) {
                pu.vy = (pu.vy + 1400f * dt).coerceAtMost(600f)
                pu.x += pu.vx * dt
                val wallCol = if (pu.vx > 0f) ((pu.x + 36f) / ts).toInt() else (pu.x / ts).toInt()
                if (level.isSolid(wallCol, ((pu.y + 18f) / ts).toInt())) pu.vx = -pu.vx
                pu.y += pu.vy * dt
                val botRow = ((pu.y + 36f) / ts).toInt()
                if (level.isSolid(((pu.x + 18f) / ts).toInt(), botRow)) {
                    pu.y = botRow * ts - 36f; pu.vy = 0f
                }
            }
            if (overlaps(player.x, player.y, player.width, player.height, pu.x, pu.y, 36f, 36f)) {
                pu.active = false
                score += 500
                if (pu.kind == PowerUpKind.MUSHROOM && player.powerState == PowerState.SMALL) {
                    player.y -= 26f
                    player.powerState = PowerState.SUPER
                } else {
                    if (player.powerState == PowerState.SMALL) player.y -= 26f
                    player.powerState = PowerState.FIRE
                }
            }
        }

        // Fireballs
        for (fb in fireballs) {
            if (!fb.active) continue
            fb.vy = (fb.vy + 1500f * dt).coerceAtMost(650f)
            fb.x += fb.vx * dt
            fb.y += fb.vy * dt
            val col = ((fb.x + 8f) / ts).toInt()
            val row = ((fb.y + 8f) / ts).toInt()
            if (level.isSolid(col, row)) {
                if (fb.vy > 0f && !level.isSolid(col, row - 1)) {
                    fb.y = row * ts - 16f; fb.vy = -340f
                } else fb.active = false
            }
            for (e in level.enemies) {
                if (e.alive && overlaps(fb.x, fb.y, 16f, 16f, e.x, e.y, e.width, e.height)) {
                    e.alive = false; fb.active = false; score += 200
                }
            }
        }

        // Enemies & Sliding Shells
        for (e in level.enemies) {
            if (!e.alive) continue
            e.vy = (e.vy + 1500f * dt).coerceAtMost(650f)
            val speed = if (e.isShell) (if (e.shellSliding) e.vx else 0f) else e.vx
            e.x += speed * dt
            val edgeCol = if (speed > 0f) ((e.x + e.width) / ts).toInt() else (e.x / ts).toInt()
            if (level.isSolid(edgeCol, ((e.y + 14f) / ts).toInt()) || e.x < 0f) e.vx = -e.vx
            e.y += e.vy * dt
            val botRow = ((e.y + e.height) / ts).toInt()
            if (level.isSolid(((e.x + 18f) / ts).toInt(), botRow)) { e.y = botRow * ts - e.height; e.vy = 0f }

            if (e.isShell && e.shellSliding) {
                level.enemies.filter { it !== e && it.alive && overlaps(e.x, e.y, e.width, e.height, it.x, it.y, it.width, it.height) }
                    .forEach { it.alive = false; score += 200 }
            }

            if (overlaps(player.x, player.y, player.width, player.height, e.x, e.y, e.width, e.height)) {
                val stomped = player.vy > 0f && (player.y + player.height - e.y) < 24f
                if (stomped) {
                    player.vy = -440f
                    score += 150
                    if (e.kind == EnemyKind.WALKER_BOT) e.alive = false
                    else if (!e.isShell) { e.isShell = true; e.shellSliding = false }
                    else { e.shellSliding = !e.shellSliding; e.vx = if (player.facingRight) 420f else -420f }
                } else if (e.isShell && !e.shellSliding) {
                    e.shellSliding = true; e.vx = if (player.facingRight) 420f else -420f
                } else if (player.invulnTimer <= 0f) {
                    if (player.powerState != PowerState.SMALL) {
                        player.powerState = PowerState.SMALL
                        player.invulnTimer = 1.6f
                    } else screenState = ScreenState.GAME_OVER
                }
            }
        }
    }

    private fun overlaps(ax: Float, ay: Float, aw: Float, ah: Float, bx: Float, by: Float, bw: Float, bh: Float): Boolean =
        ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val fw = w.toFloat(); val fh = h.toFloat()
        leftBtn.set(36f, fh - 165f, 176f, fh - 35f)
        rightBtn.set(196f, fh - 165f, 336f, fh - 35f)
        jumpBtn.set(fw - 190f, fh - 175f, fw - 36f, fh - 35f)
        fireBtn.set(fw - 350f, fh - 165f, fw - 210f, fh - 35f)
        pauseBtn.set(fw - 135f, 22f, fw - 24f, 82f)

        val cx = fw * 0.5f; val cy = fh * 0.5f
        modalPrimaryBtn.set(cx - 180f, cy - 30f, cx + 180f, cy + 40f)
        modalSecondaryBtn.set(cx - 180f, cy + 60f, cx + 180f, cy + 130f)
        modalQuitBtn.set(cx - 180f, cy + 150f, cx + 180f, cy + 220f)
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.04f)
        lastFrameNs = now
        updatePhysics(dt)

        val w = width.toFloat(); val h = height.toFloat()
        val worldHeightPx = level.heightTiles * level.tileSize
        val scale = h / worldHeightPx

        // Sky Gradient
        paint.shader = LinearGradient(0f, 0f, 0f, h, level.config.skyTopColor, level.config.skyBottomColor, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(-cameraX, 0f)

        drawWorldTiles(canvas)
        drawEntities(canvas)
        canvas.restore()

        drawHudAndControls(canvas, w, h)
        postInvalidateOnAnimation()
    }

    private fun drawWorldTiles(canvas: Canvas) {
        val ts = level.tileSize
        for (r in 0 until level.heightTiles) {
            for (c in 0 until level.widthTiles) {
                val x = c * ts; val y = r * ts
                when (level.getTile(c, r)) {
                    TileType.GROUND -> {
                        paint.color = level.config.groundBodyColor; canvas.drawRect(x, y, x + ts, y + ts, paint)
                        paint.color = level.config.groundTopColor; canvas.drawRect(x, y, x + ts, y + 12f, paint)
                    }
                    TileType.BRICK -> {
                        paint.color = 0xFFD84315.toInt(); canvas.drawRect(x + 1f, y + 1f, x + ts - 1f, y + ts - 1f, paint)
                    }
                    TileType.QUESTION_COIN, TileType.QUESTION_POWER -> {
                        paint.color = 0xFFFFB300.toInt(); canvas.drawRoundRect(x + 1f, y + 1f, x + ts - 1f, y + ts - 1f, 6f, 6f, paint)
                        textPaint.color = 0xFF3E2723.toInt(); textPaint.textSize = 30f; textPaint.typeface = Typeface.DEFAULT_BOLD
                        canvas.drawText("?", x + 15f, y + 35f, textPaint)
                    }
                    TileType.USED_BLOCK -> {
                        paint.color = 0xFF6D4C41.toInt(); canvas.drawRect(x + 1f, y + 1f, x + ts - 1f, y + ts - 1f, paint)
                    }
                    TileType.PIPE_TOP -> {
                        paint.color = 0xFF2E7D32.toInt(); canvas.drawRect(x - 4f, y, x + ts + 4f, y + ts, paint)
                    }
                    TileType.PIPE_BODY -> {
                        paint.color = 0xFF43A047.toInt(); canvas.drawRect(x + 2f, y, x + ts - 2f, y + ts, paint)
                    }
                    TileType.FLAGPOLE -> {
                        paint.color = 0xFFECEFF1.toInt(); canvas.drawRect(x + 20f, y, x + 28f, y + ts, paint)
                        if (r == 3) {
                            paint.color = 0xFFE53935.toInt()
                            canvas.drawRect(x + 28f, y + 4f, x + 68f, y + 32f, paint)
                        }
                    }
                    TileType.EMPTY -> {}
                }
            }
        }
        for (mp in level.movingPlatforms) {
            paint.color = 0xFFFF8F00.toInt()
            canvas.drawRoundRect(mp.x, mp.y, mp.x + mp.width, mp.y + mp.height, 6f, 6f, paint)
        }
    }
 
    private fun drawEntities(canvas: Canvas) {
        // Spinning Gold Coins
        for (pc in popCoins) {
            paint.color = 0xFFFFD600.toInt(); canvas.drawOval(pc.x + 2f, pc.y, pc.x + 18f, pc.y + 22f, paint)
            paint.color = 0xFFFF8F00.toInt(); canvas.drawRect(pc.x + 8f, pc.y + 5f, pc.x + 12f, pc.y + 17f, paint)
        }

        // Power-Ups (Spotted Mushroom & Glowing Fire Flower)
        for (pu in powerUps.filter { it.active }) {
            if (pu.kind == PowerUpKind.MUSHROOM) {
                paint.color = 0xFFFFE0B2.toInt() // Stem
                canvas.drawRoundRect(pu.x + 9f, pu.y + 18f, pu.x + 27f, pu.y + 36f, 6f, 6f, paint)
                paint.color = 0xFFE53935.toInt() // Red Cap
                canvas.drawArc(pu.x + 2f, pu.y + 2f, pu.x + 34f, pu.y + 32f, 180f, 180f, true, paint)
                paint.color = Color.WHITE // White Spots
                canvas.drawCircle(pu.x + 12f, pu.y + 12f, 4f, paint)
                canvas.drawCircle(pu.x + 24f, pu.y + 12f, 4f, paint)
            } else {
                paint.color = 0xFF43A047.toInt() // Stem
                canvas.drawRect(pu.x + 15f, pu.y + 18f, pu.x + 21f, pu.y + 36f, paint)
                paint.color = 0xFFFF3D00.toInt() // Outer Petals
                canvas.drawOval(pu.x + 4f, pu.y + 4f, pu.x + 32f, pu.y + 24f, paint)
                paint.color = 0xFFFFD600.toInt() // Center
                canvas.drawOval(pu.x + 10f, pu.y + 8f, pu.x + 26f, pu.y + 20f, paint)
            }
        }

        // Fireballs
        for (fb in fireballs.filter { it.active }) {
            paint.color = 0xFFFF3D00.toInt(); canvas.drawCircle(fb.x + 8f, fb.y + 8f, 9f, paint)
            paint.color = 0xFFFFEA00.toInt(); canvas.drawCircle(fb.x + 8f, fb.y + 8f, 5f, paint)
        }

        // Enemies (Shaped Walker Bots & Shell Troopers)
        for (e in level.enemies.filter { it.alive }) {
            if (e.kind == EnemyKind.WALKER_BOT) {
                paint.color = 0xFFFFE0B2.toInt() // Body
                canvas.drawRoundRect(e.x + 8f, e.y + 16f, e.x + 28f, e.y + 30f, 6f, 6f, paint)
                paint.color = 0xFF6D4C41.toInt() // Mushroom Dome Head
                canvas.drawArc(e.x + 1f, e.y, e.x + 35f, e.y + 32f, 180f, 180f, true, paint)
                paint.color = 0xFF212121.toInt() // Feet
                canvas.drawOval(e.x + 3f, e.y + 26f, e.x + 16f, e.y + 34f, paint)
                canvas.drawOval(e.x + 20f, e.y + 26f, e.x + 33f, e.y + 34f, paint)
                paint.color = Color.WHITE // Angry Eyes
                canvas.drawCircle(e.x + 13f, e.y + 12f, 3f, paint)
                canvas.drawCircle(e.x + 23f, e.y + 12f, 3f, paint)
            } else {
                // Green Shell Dome
                paint.color = 0xFF00C853.toInt()
                canvas.drawArc(e.x + 2f, e.y + (if (e.isShell) 4f else 14f), e.x + 34f, e.y + e.height, 180f, 180f, true, paint)
                paint.color = 0xFFFFF9C4.toInt() // Shell Rim
                canvas.drawRect(e.x + 3f, e.y + e.height - 8f, e.x + 33f, e.y + e.height - 3f, paint)
                if (!e.isShell) {
                    paint.color = 0xFFFFD54F.toInt() // Trooper Head
                    canvas.drawCircle(e.x + (if (e.vx < 0f) 9f else 27f), e.y + 12f, 9f, paint)
                }
            }
        }

        // Hero Character (Cap, Visor/Face, Shirt, Overalls & Animated Boots)
        if (player.invulnTimer <= 0f || ((player.invulnTimer * 16).toInt() % 2 == 0)) {
            val px = player.x; val py = player.y; val pw = player.width; val ph = player.height
            val dir = if (player.facingRight) 1f else -1f
            val shirtColor = if (player.powerState == PowerState.FIRE) Color.WHITE else 0xFFE53935.toInt()
            val overallColor = if (player.powerState == PowerState.FIRE) 0xFFD32F2F.toInt() else 0xFF1565C0.toInt()

            // Animated Boots
            val stride = kotlin.math.sin(player.animTimer) * 5f
            paint.color = 0xFF4E342E.toInt()
            canvas.drawRoundRect(px + 3f + stride, py + ph - 9f, px + 16f + stride, py + ph, 4f, 4f, paint)
            canvas.drawRoundRect(px + 18f - stride, py + ph - 9f, px + 31f - stride, py + ph, 4f, 4f, paint)

            // Torso Shirt & Overalls
            paint.color = shirtColor
            canvas.drawRoundRect(px + 5f, py + ph * 0.40f, px + pw - 5f, py + ph * 0.72f, 6f, 6f, paint)
            paint.color = overallColor
            canvas.drawRoundRect(px + 6f, py + ph * 0.54f, px + pw - 6f, py + ph - 7f, 5f, 5f, paint)

            // Head & Face
            val headR = pw * 0.38f
            val headCy = py + headR + 4f
            paint.color = 0xFFFFCC80.toInt()
            canvas.drawCircle(px + pw * 0.5f, headCy, headR, paint)

            // Cap & Brim
            paint.color = shirtColor
            canvas.drawArc(px + 3f, py, px + pw - 3f, py + headR * 1.9f, 180f, 180f, true, paint)
            val brimX = if (player.facingRight) px + pw * 0.45f else px
            canvas.drawRect(brimX, py + headR * 0.85f, brimX + pw * 0.55f, py + headR * 1.15f, paint)

            // Eye
            paint.color = 0xFF212121.toInt()
            canvas.drawCircle(px + pw * 0.5f + dir * 5f, headCy, 2.5f, paint)
        }
    }

    private fun drawHudAndControls(canvas: Canvas, w: Float, h: Float) {
        textPaint.color = Color.WHITE; textPaint.textSize = 26f; textPaint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("SCORE: $score   COINS: $coins   ${level.config.title}   TIME: ${stageTimer.toInt()}", 28f, 52f, textPaint)

        drawPad(canvas, pauseBtn, "II", 0xAA1C2833.toInt())
        drawPad(canvas, leftBtn, "◀", 0x991E2D3D.toInt())
        drawPad(canvas, rightBtn, "▶", 0x991E2D3D.toInt())
        drawPad(canvas, jumpBtn, "JUMP", 0xCC00C853.toInt())
        if (player.powerState == PowerState.FIRE) {
            drawPad(canvas, fireBtn, "FIRE", 0xCCFF3D00.toInt())
        }

        if (screenState != ScreenState.PLAYING) {
            paint.color = 0xDD0B132B.toInt(); canvas.drawRect(0f, 0f, w, h, paint)
            val cx = w * 0.5f; val cy = h * 0.5f
            textPaint.textSize = 48f; textPaint.color = 0xFFFFD600.toInt()
            val banner = when (screenState) {
                ScreenState.START_MENU -> "SUPER ASTRO HOPPER"
                ScreenState.PAUSED -> "GAME PAUSED"
                ScreenState.STAGE_CLEAR -> "STAGE CLEAR!"
                ScreenState.VICTORY_ALL -> "ALL WORLDS CONQUERED!"
                else -> "GAME OVER"
            }
            canvas.drawText(banner, cx - textPaint.measureText(banner) * 0.5f, cy - 90f, textPaint)
            val primaryLabel = when (screenState) {
                ScreenState.START_MENU -> "START GAME"
                ScreenState.PAUSED -> "RESUME"
                ScreenState.STAGE_CLEAR -> "NEXT STAGE ▶"
                else -> "PLAY AGAIN"
            }
            drawPad(canvas, modalPrimaryBtn, primaryLabel, 0xFF00C853.toInt())
            if (screenState == ScreenState.PAUSED) drawPad(canvas, modalSecondaryBtn, "RESTART STAGE", 0xFFFF8F00.toInt())
            drawPad(canvas, modalQuitBtn, "QUIT GAME", 0xFFE53935.toInt())
        }
    }

    private fun drawPad(canvas: Canvas, r: RectF, label: String, color: Int) {
        paint.color = color; canvas.drawRoundRect(r, 16f, 16f, paint)
        textPaint.color = Color.WHITE; textPaint.textSize = 24f
        canvas.drawText(label, r.centerX() - textPaint.measureText(label) * 0.5f, r.centerY() + 8f, textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val idx = event.actionIndex
        if (idx < 0 || idx >= event.pointerCount) return true
        val x = event.getX(idx); val y = event.getY(idx)

        if (screenState != ScreenState.PLAYING) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                when {
                    modalPrimaryBtn.contains(x, y) -> {
                        when (screenState) {
                            ScreenState.START_MENU, ScreenState.PAUSED -> screenState = ScreenState.PLAYING
                            ScreenState.STAGE_CLEAR -> { loadStage(stageIndex + 1, resetStats = false); screenState = ScreenState.PLAYING }
                            else -> { loadStage(0, resetStats = true); screenState = ScreenState.PLAYING }
                        }
                    }
                    screenState == ScreenState.PAUSED && modalSecondaryBtn.contains(x, y) -> {
                        loadStage(stageIndex, resetStats = false); screenState = ScreenState.PLAYING
                    }
                    modalQuitBtn.contains(x, y) -> onQuitRequested()
                }
            }
            return true
        }

        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            if (pauseBtn.contains(x, y)) { screenState = ScreenState.PAUSED; return true }
            if (jumpBtn.contains(x, y) && (player.onGround || player.coyoteTimer > 0f)) {
                player.vy = -660f; player.onGround = false; player.coyoteTimer = 0f
            }
            if (fireBtn.contains(x, y) && player.powerState == PowerState.FIRE && fireballs.count { it.active } < 3) {
                val vx = if (player.facingRight) 460f else -460f
                fireballs.add(Fireball(player.x + 12f, player.y + 24f, vx))
            }
        }

        leftHeld = false; rightHeld = false; jumpHeld = false
        if (event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL) {
            for (p in 0 until event.pointerCount) {
if (event.actionMasked == MotionEvent.ACTION_POINTER_UP && p == idx) continue
val px = event.getX(p); val py = event.getY(p)
if (leftBtn.contains(px, py)) leftHeld = true
if (rightBtn.contains(px, py)) rightHeld = true
if (jumpBtn.contains(px, py)) jumpHeld = true
}
}
return true
}
}
