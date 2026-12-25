package com.example.thorshowdown.data.types

import com.example.thorshowdown.data.moves.MoveData
import com.example.thorshowdown.data.moves.MoveInfo
import java.io.File

/** The data files the app ships, read from the source tree. */
object BundledData {
    private const val DATA_DIR = "src/main/assets/data"

    val types: TypeData by lazy { TypeData.parse(File(DATA_DIR, "types.json").readText()) }
    val moves: Map<String, MoveInfo> by lazy { MoveData.parse(File(DATA_DIR, "moves.json").readText()) }
}
