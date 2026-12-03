package com.arcade.astrohopper.world

import com.arcade.astrohopper.model.WarpPipe

enum class TileType(val solid: Boolean) {
    EMPTY(false), GROUND(true), BRICK(true), Q_COIN(true),
    Q_POWER(true), Q_STAR(true), Q_JETPACK(true), USED_BLOCK(true),
    PIPE(true), WARP_PIPE(true), LAVA(false), FLAG_POLE(false)
}

data class StageConfig(
    val id: String,
    val name: String,
    val skyTop: Int,
    val skyBottom: Int,
    val groundTopColor: Int,
    val groundBodyColor: Int,
    val isFortress: Boolean = false,
    val gridRows: List<String>,
    val warpPipes: List<WarpPipe> = emptyList()
)

class LevelMap(val config: StageConfig) {
    val tileSize = 48f
    val rows = config.gridRows.size
    val cols = config.gridRows.maxOf { it.length }
    val tiles = Array(rows) { r ->
        Array(cols) { c ->
            when (config.gridRows[r].getOrElse(c) { '.' }) {
                '#' -> TileType.GROUND
                'B' -> TileType.BRICK
                '?' -> TileType.Q_COIN
                'P' -> TileType.Q_POWER
                '*' -> TileType.Q_STAR
                'J' -> TileType.Q_JETPACK
                'T' -> TileType.PIPE
                'W' -> TileType.WARP_PIPE
                'L' -> TileType.LAVA
                'F' -> TileType.FLAG_POLE
                else -> TileType.EMPTY
            }
        }
    }

    fun getTile(col: Int, row: Int): TileType =
        if (row in 0 until rows && col in 0 until cols) tiles[row][col] else TileType.EMPTY

    fun setTile(col: Int, row: Int, type: TileType) {
        if (row in 0 until rows && col in 0 until cols) tiles[row][col] = type
    }
}
