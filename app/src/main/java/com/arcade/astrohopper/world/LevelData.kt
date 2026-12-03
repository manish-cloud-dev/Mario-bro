package com.arcade.astrohopper.world

import com.arcade.astrohopper.model.*

enum class TileType {
    EMPTY,
    GROUND,
    BRICK,
    QUESTION_COIN,
    QUESTION_POWER,
    USED_BLOCK,
    PIPE_TOP,
    PIPE_BODY,
    FLAGPOLE
}

data class StageConfig(
    val stageNumber: Int,
    val title: String,
    val skyTopColor: Int,
    val skyBottomColor: Int,
    val groundTopColor: Int,
    val groundBodyColor: Int,
    val rows: List<String>
)

class LevelMap(val config: StageConfig) {
    val tileSize = 48f
    val heightTiles = config.rows.size
    val widthTiles = config.rows.maxOf { it.length }

    val tiles = Array(heightTiles) { r ->
        Array(widthTiles) { c ->
            val ch = config.rows[r].getOrElse(c) { '.' }
            when (ch) {
                '#' -> TileType.GROUND
                'B' -> TileType.BRICK
                '?' -> TileType.QUESTION_COIN
                'P' -> TileType.QUESTION_POWER
                '[' -> TileType.PIPE_TOP
                '|' -> TileType.PIPE_BODY
                'F' -> TileType.FLAGPOLE
                else -> TileType.EMPTY
            }
        }
    }

    val enemies = ArrayList<Enemy>()
    val movingPlatforms = ArrayList<MovingPlatform>()
    var flagX = (widthTiles - 5) * tileSize

    init {
        for (r in 0 until heightTiles) {
            for (c in 0 until widthTiles) {
                val ch = config.rows[r].getOrElse(c) { '.' }
                val wx = c * tileSize + 6f
                val wy = r * tileSize
                when (ch) {
                    'G' -> enemies.add(Enemy(EnemyKind.WALKER_BOT, wx, wy + 12f))
                    'K' -> enemies.add(Enemy(EnemyKind.SHELL_TROOPER, wx, wy))
                    'M' -> movingPlatforms.add(
                        MovingPlatform(
                            minX = (c - 2) * tileSize,
                            maxX = (c + 3) * tileSize,
                            x = c * tileSize,
                            y = wy + 12f
                        )
                    )
                    'F' -> flagX = c * tileSize + tileSize * 0.5f
                }
            }
        }
    }

    fun getTile(col: Int, row: Int): TileType {
        if (row < 0 || row >= heightTiles || col < 0 || col >= widthTiles) return TileType.EMPTY
        return tiles[row][col]
    }

    fun isSolid(col: Int, row: Int): Boolean {
        val t = getTile(col, row)
        return t != TileType.EMPTY && t != TileType.FLAGPOLE
    }
}

object StageRepository {
    val stages = listOf(
        // WORLD 1-1: SUNNY GRASSLAND
        StageConfig(
            stageNumber = 1,
            title = "WORLD 1-1: SUNNY GRASSLAND",
            skyTopColor = 0xFF1E88E5.toInt(),
            skyBottomColor = 0xFF90CAF9.toInt(),
            groundTopColor = 0xFF43A047.toInt(),
            groundBodyColor = 0xFF795548.toInt(),
            rows = listOf(
                "............................................................",
                "............................................................",
                "............................................................",
                "....................................................F.......",
                "...................P................................F.......",
                "........................................BB?BB.......F.......",
                "........?....B?P?B..................................F.......",
                "...................................M................F.......",
                "......................[........[....................F.......",
                "..........G...........|...G....|........K.......G...F.......",
                "####################################..######################",
                "####################################..######################"
            )
        ),

        // WORLD 1-2: CRYSTAL CAVERN
        StageConfig(
            stageNumber = 2,
            title = "WORLD 1-2: CRYSTAL CAVERN",
            skyTopColor = 0xFF0D1B2A.toInt(),
            skyBottomColor = 0xFF1B263B.toInt(),
            groundTopColor = 0xFF00ACC1.toInt(),
            groundBodyColor = 0xFF37474F.toInt(),
            rows = listOf(
                "############################################################",
                "............................................................",
                "............................................................",
                "....................................................F.......",
                "..............BBBBPBBBB.............................F.......",
                "....................................?...?...........F.......",
                ".......B?B..........................................F.......",
                "........................[........M..................F.......",
                "................G.......|.................[.........F.......",
                "..........G.............|.....K...........|....G....F.......",
                "########################...##########...####################",
                "########################...##########...####################"
            )
        ),

        // WORLD 1-3: SKY CASTLE FORTRESS (Narrow 2-tile valleys for easy jumping)
        StageConfig(
            stageNumber = 3,
            title = "WORLD 1-3: SKY CASTLE FORTRESS",
            skyTopColor = 0xFF311B92.toInt(),
            skyBottomColor = 0xFFFF7043.toInt(),
            groundTopColor = 0xFFCFD8DC.toInt(),
            groundBodyColor = 0xFF546E7A.toInt(),
            rows = listOf(
                "............................................................",
                "............................................................",
                "....................................................F.......",
                ".......................P............................F.......",
                ".....................................BBB?BBB........F.......",
                ".........?.........M................M...............F.......",
                "....................................................F.......",
                "..................BBB...............[...............F.......",
                ".......G......................K.....|.........G.....F.......",
                "....................................|....K..........F.......",
                "###############..#############...###########################",
                "###############..#############...###########################"
            )
        )
    )
}

