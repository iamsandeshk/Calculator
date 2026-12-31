package com.iamsandeshk.calculator.data

import android.content.Context
import android.util.AtomicFile
import com.iamsandeshk.calculator.engine.Grouping
import com.iamsandeshk.calculator.tape.Tape
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.Locale

enum class ThemeMode(val title: String) {
    BY_KEYPAD("Light basic, dark scientific"), LIGHT("Light"), DARK("Dark"), SYSTEM("Same as phone")
}

enum class OneHanded(val title: String) { OFF("Off"), LEFT("Left"), RIGHT("Right") }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.BY_KEYPAD,
    val degrees: Boolean = true,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val snow: Boolean = true,
    val oneHanded: OneHanded = OneHanded.OFF,
    val grouping: Grouping = defaultGrouping(),
    val currency: String = "₹",
)

private fun defaultGrouping() = if (Locale.getDefault().country == "IN") Grouping.INDIAN else Grouping.WESTERN

@Serializable
data class HistoryEntry(val id: Long, val time: Long, val expression: String, val result: String, val exact: String, val label: String = "")

@Serializable
data class Saved(
    val tape: Tape = Tape(),
    val input: String = "",
    val cursor: Int = 0,
    val editing: Int? = null,
    val scientific: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
    val settings: Settings = Settings(),
    val tools: Map<String, Map<String, String>> = emptyMap(),
)

/** Everything the app remembers, in one private file that is replaced whole, so a crash can't half-write it. */
class Store(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "calculator.json"))

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Synchronized
    fun load(): Saved = try {
        json.decodeFromString(AtomicFile(file).readFully().decodeToString())
    } catch (_: IOException) {
        Saved()
    } catch (_: IllegalArgumentException) {
        // Unreadable data is set aside, not deleted.
        file.renameTo(File(file.path + ".damaged"))
        Saved()
    }

    @Synchronized
    fun save(state: Saved) {
        val target = AtomicFile(file)
        val out = target.startWrite()
        try {
            out.write(json.encodeToString(Saved.serializer(), state).encodeToByteArray())
            target.finishWrite(out)
        } catch (e: IOException) {
            target.failWrite(out)
            throw e
        }
    }
}
