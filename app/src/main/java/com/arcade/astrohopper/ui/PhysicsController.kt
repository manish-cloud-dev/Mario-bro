package com.arcade.astrohopper.ui

import android.graphics.RectF
import com.arcade.astrohopper.model.*
import com.arcade.astrohopper.world.StageRepository
import com.arcade.astrohopper.world.TileType
import kotlin.math.abs

class PhysicsController(private val v: PlatformerView) {

    fun triggerJump() {
        val p = v.player
        if (p.onGround || p.coyoteTimer > 0f) {
            p.vy = -760f; p.onGround = false; p.coyoteTimer = 0f; p.ridingPlatform = null
            v.sound.playJump()
        } else if (p.hasJetpack && p.jetpackFuel > 0f) {
            p.vy = -540f; p.jetpackFuel = (p.jetpackFuel - 0.35f).coerceAtLeast(0f)
            v.sound.playFireball()
        }
    }

    fun shootFireball() {
        val p = v.player
        if (p.power != PowerState.FIRE) return
        val dir = if (p.facingRight) 1f else -1f
        v.fireballs.add(Fireball(p.x + p.width * 0.5f, p.y + 22f, dir * 480f, 60f))
        v.sound.playFireball()
    }

    fun update(dt: Float, joyX: Float, downHeld: Boolean, jumpHeld: Boolean) {
        val p = v.player
        if (p.invulnTimer > 0f) p.invulnTimer -= dt
        if (p.starTimer > 0f) p.starTimer -= dt
        if (p.coyoteTimer > 0f) p.coyoteTimer -= dt
        if (p.onGround && p.hasJetpack) p.jetpackFuel = 1f

        v.platforms.forEach { plat ->
            val oldX = plat.x
            plat.x += plat.speed * plat.dir * dt
            if (plat.x > plat.endX) { plat.x = plat.endX; plat.dir = -1f }
            if (plat.x < plat.startX) { plat.x = plat.startX; plat.dir = 1f }
            plat.deltaX = plat.x - oldX
        }
        p.ridingPlatform?.let { p.x += it.deltaX }

        val maxSpeed = if (p.isStarActive) 350f else 280f
        if (abs(joyX) > 0.12f) {
            p.facingRight = joyX > 0f
            p.vx = joyX * maxSpeed
        } else p.vx = 0f

        if (downHeld && p.onGround) {
            val col = ((p.x + p.width * 0.5f) / 48f).toInt()
            val row = ((p.y + p.height + 4f) / 48f).toInt()
            v.level.config.warpPipes.firstOrNull { abs(it.entryCol - col) <= 1 && it.entryRow == row }?.let { pipe ->
                p.x = pipe.destX; p.y = pipe.destY; p.vy = 0f; v.sound.playWarpPipe()
            }
        }

        val grav = if (!jumpHeld && p.vy < -220f) 2400f else 1550f
        p.vy = (p.vy + grav * dt).coerceAtMost(920f)
        moveAndCollide(dt)
        updateItemsAndEnemies(dt)

        v.camX = (p.x - v.virtualWidth * 0.35f).coerceIn(0f, (v.level.cols * 48f - v.virtualWidth).coerceAtLeast(0f))
        v.camY = if (p.y >= 16 * 48f) 16 * 48f else 0f
    }

    private fun moveAndCollide(dt: Float) {
        val p = v.player
        p.x += p.vx * dt; p.y += p.vy * dt
        p.onGround = false; p.ridingPlatform = null
        val c0 = (p.x / 48f).toInt(); val c1 = ((p.x + p.width) / 48f).toInt()
        val rTop = (p.y / 48f).toInt(); val rBot = ((p.y + p.height) / 48f).toInt()

        for (r in rTop..rBot) for (c in c0..c1) {
            val t = v.level.getTile(c, r)
            if (t == TileType.LAVA && !p.isStarActive) { v.hurtPlayer(); return }
            if (t == TileType.FLAG_POLE) {
                v.sound.playStageClear()
                v.state = if (v.stageIdx < StageRepository.stages.lastIndex) ScreenState.STAGE_CLEAR else ScreenState.VICTORY_ALL
                return
            }
            if (t.solid) {
                if (p.vy >= 0f && p.y + p.height - p.vy * dt <= r * 48f + 12f) {
                    p.y = r * 48f - p.height; p.vy = 0f; p.onGround = true; p.coyoteTimer = 0.1f
                } else if (p.vy < 0f && p.y - p.vy * dt >= (r + 1) * 48f - 12f) {
                    p.y = (r + 1) * 48f; p.vy = 40f; hitBlock(c, r, t)
                }
            }
        }
        v.platforms.forEach { plat ->
            if (p.vy >= 0f && p.x + p.width > plat.x && p.x < plat.x + plat.width && p.y + p.height in plat.y..(plat.y + 18f)) {
                p.y = plat.y - p.height; p.vy = 0f; p.onGround = true; p.ridingPlatform = plat
            }
        }
        if (p.y in (13.6f * 48f)..(15.8f * 48f)) v.hurtPlayer()
    }

    private fun hitBlock(c: Int, r: Int, t: TileType) {
        val wx = c * 48f + 6f; val wy = r * 48f
        when (t) {
            TileType.Q_COIN -> { v.awardCoin(1); v.level.setTile(c, r, TileType.USED_BLOCK) }
            TileType.Q_POWER -> {
                val type = if (v.player.power == PowerState.SMALL) ItemType.MUSHROOM else ItemType.FIRE_FLOWER
                v.items.add(PowerUpItem(wx, wy, type)); v.sound.playPowerUp(); v.level.setTile(c, r, TileType.USED_BLOCK)
            }
            TileType.Q_STAR -> { v.items.add(PowerUpItem(wx, wy, ItemType.STAR_POWER)); v.sound.playPowerUp(); v.level.setTile(c, r, TileType.USED_BLOCK) }
            TileType.Q_JETPACK -> { v.items.add(PowerUpItem(wx, wy, ItemType.JETPACK)); v.sound.playPowerUp(); v.level.setTile(c, r, TileType.USED_BLOCK) }
            TileType.BRICK -> if (v.player.power != PowerState.SMALL) { v.level.setTile(c, r, TileType.EMPTY); v.sound.playStomp() }
            else -> Unit
        }
    }

    private fun updateItemsAndEnemies(dt: Float) {
        val p = v.player
        val pRect = RectF(p.x, p.y, p.x + p.width, p.y + p.height)
        v.worldCoins.removeAll { c -> if (RectF.intersects(pRect, c)) { v.awardCoin(1); true } else false }

        // Power-up items emerge, then fall with gravity onto the floor so player can reach them!
        v.items.forEach { it ->
            if (it.collected) return@forEach
            if (it.emerging) {
                it.y -= 75f * dt
                if (it.y <= it.emergeY) { it.emerging = false; it.vy = 0f }
            } else {
                it.vy = (it.vy + 1200f * dt).coerceAtMost(700f)
                it.x += it.vx * dt
                it.y += it.vy * dt
                val footCol = ((it.x + 18f) / 48f).toInt()
                val footRow = ((it.y + 36f) / 48f).toInt()
                if (v.level.getTile(footCol, footRow).solid) {
                    it.y = footRow * 48f - 36f; it.vy = 0f
                }
                val wallCol = ((if (it.vx > 0f) it.x + 36f else it.x) / 48f).toInt()
                val midRow = ((it.y + 18f) / 48f).toInt()
                if (v.level.getTile(wallCol, midRow).solid) it.vx = -it.vx
            }
            if (RectF.intersects(pRect, RectF(it.x, it.y, it.x + 36f, it.y + 36f))) {
                it.collected = true; v.score += 500; v.sound.playPowerUp()
                when (it.type) {
                    ItemType.MUSHROOM -> if (p.power == PowerState.SMALL) p.power = PowerState.SUPER
                    ItemType.FIRE_FLOWER -> p.power = PowerState.FIRE
                    ItemType.STAR_POWER -> p.starTimer = 9f
                    ItemType.JETPACK -> { p.hasJetpack = true; p.jetpackFuel = 1f }
                }
            }
        }

        v.enemies.forEach { e ->
            if (!e.alive) { e.squishedTimer -= dt; return@forEach }
            e.x += e.vx * dt; if (abs(e.x - e.homeX) > 140f) e.vx = -e.vx
            if (e.type == EnemyType.LAVA_BOSS) {
                e.attackCooldown -= dt
                if (e.attackCooldown <= 0f) {
                    e.attackCooldown = 2.1f
                    val dir = if (p.x < e.x) -1f else 1f
                    v.fireballs.add(Fireball(e.x + 20f, e.y + 34f, dir * 320f, 0f, fromBoss = true)); v.sound.playBossRoar()
                }
            }
            if (RectF.intersects(pRect, RectF(e.x, e.y, e.x + e.width, e.y + e.height))) {
                if (p.isStarActive || (p.vy > 0f && p.y + p.height - 14f < e.y + 18f)) {
                    p.vy = -520f; e.hp--; v.sound.playStomp()
                    if (e.hp <= 0) { e.alive = false; e.squishedTimer = 0.35f; v.score += 400 }
                } else v.hurtPlayer()
            }
        }

        v.fireballs.forEach { f ->
            if (!f.active) return@forEach
            f.x += f.vx * dt; f.life -= dt; if (f.life <= 0f) f.active = false
            val fRect = RectF(f.x - 8f, f.y - 8f, f.x + 8f, f.y + 8f)
            if (f.fromBoss && RectF.intersects(pRect, fRect)) { f.active = false; v.hurtPlayer() }
            else if (!f.fromBoss) {
                v.enemies.firstOrNull { it.alive && RectF.intersects(fRect, RectF(it.x, it.y, it.x + it.width, it.y + it.height)) }?.let {
                    f.active = false; it.hp--; v.sound.playStomp()
                    if (it.hp <= 0) { it.alive = false; v.score += 400 }
                }
            }
        }
    }
}
