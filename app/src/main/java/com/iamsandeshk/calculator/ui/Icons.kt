package com.iamsandeshk.calculator.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Line icons on a 24 unit grid, drawn for this app. */
object Icons {
    private val cache = HashMap<String, ImageVector>()

    private fun icon(name: String, data: String): ImageVector = cache.getOrPut(name) {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(data),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

    fun tool(id: String): ImageVector = icon(id, tools.getValue(id))

    val share get() = icon("share_", "M12 15V3.5M7.8 7.4 12 3.5l4.2 3.9M5 12.5v6a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-6")
    val undo get() = icon("undo_", "M8 5 4 9l4 4M4 9h10a5.5 5.5 0 0 1 0 11h-3")
    val redo get() = icon("redo_", "m16 5 4 4-4 4M20 9H10a5.5 5.5 0 0 0 0 11h3")
    val settings get() = icon("settings_", "M8.8 12a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0z M12 2.8v3M12 18.2v3M2.8 12h3M18.2 12h3M5.5 5.5l2.1 2.1M16.4 16.4l2.1 2.1M18.5 5.5l-2.1 2.1M7.6 16.4l-2.1 2.1 M5.6 12a6.4 6.4 0 1 0 12.8 0a6.4 6.4 0 1 0 -12.8 0z")
    val history get() = icon("history_", "M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.4M3.5 3.8v4.6h4.6M12 7.5V12l3 2")
    val backspace get() = icon("backspace_", "M8.5 5H19a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H8.5L2.8 12zM11.5 9.3l5.4 5.4M16.9 9.3l-5.4 5.4")
    val sign get() = icon("sign_", "M8 4v8M4 8h8M12 18h8M18 5L6 19")
    val back get() = icon("back_", "M14.5 5.5 8 12l6.5 6.5")
    val search get() = icon("search_", "M4 10.5a6.500 6.500 0 1 0 13 0a6.500 6.500 0 1 0 -13 0z M15.500 15.500l5 5")
    val close get() = icon("close_", "M6 6l12 12M18 6L6 18")
    val keyboard get() = icon("keyboard_", "M5 6h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z M7 10h.01M10.300 10h.01M13.700 10h.01M17 10h.01M8 14h8")
    val add get() = icon("add_", "M12 5v14M5 12h14")
    val copy get() = icon("copy_", "M10 8.500h8a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z M16 5.500v0a2 2 0 0 0 -2 -2h-8a2 2 0 0 0 -2 2v8a2 2 0 0 0 2 2")
    val trash get() = icon("trash_", "M4 7h16M9.500 7V4.500h5V7M6.500 7l.8 13h9.400l.8 -13M10.300 11v5.500M13.700 11v5.500")
    val tape get() = icon("tape_", "M12 4v11M7.500 11l4.500 4.500 4.500 -4.500M5 20h14")
    val menu get() = icon("menu_", "M5.5 3.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M15.5 3.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M5.5 13.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M17 13.8v6.4M13.8 17h6.4")

    private val tools = mapOf(
        "cgpa" to "M2.5 9 12 4.5 21.5 9 12 13.5zM6.5 11v4.8c1.5 1.6 3.4 2.4 5.5 2.4s4-.8 5.5-2.4V11M21.5 9v5.5",
        "sgpa" to "M5 3.5h10l4 4v13H5zM15 3.5v4h4M8.5 16.5l3-7 3 7M9.6 14h3.8",
        "cgpa_percent" to "M4 8.5h13M14 5l3.5 3.5L14 12 M5.2 15.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M13.2 20a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M15 14.5l-8 6.5",
        "attendance" to "M6.5 5h11a3 3 0 0 1 3 3v9.5a3 3 0 0 1 -3 3h-11a3 3 0 0 1 -3 -3v-9.5a3 3 0 0 1 3 -3z M3.5 9.5h17M8 3v3.5M16 3v3.5M8.5 14.8l2.5 2.4 4.5-4.6",
        "marks" to "M3.3 12a8.7 8.7 0 1 0 17.4 0a8.7 8.7 0 1 0 -17.4 0z M7.2 12a4.8 4.8 0 1 0 9.6 0a4.8 4.8 0 1 0 -9.6 0z M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
        "emi" to "M3 9.5 12 4l9 5.5zM5.5 12.5V17M10 12.5V17M14 12.5V17M18.5 12.5V17M3.5 20h17",
        "gst" to "M5 3.5h14v17l-2.4-1.6-2.3 1.6-2.3-1.6-2.3 1.6-2.3-1.6L5 20.500zM15 8l-6 6.500 M8.4 8.6a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z M13.6 13.9a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
        "discount" to "M3.500 12.500v-8h8l9 9-8 8z M6.4 8.8a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0 -2.8 0z",
        "sip" to "M3.500 20.500h17M6 17v-3M11 17v-6M16 17V8.500M4.500 9.500 10 5.500l3 1.500 6-3.500M15.500 3.300l3.700.100-.700 3.500",
        "interest" to "M8 5h8M8 8.6h8M8 5h2.5a3.6 3.6 0 0 1 0 7.2H8l5.5 6.3",
        "profit" to "M12 3.500V12l6.500 5.500 M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z M12 12h8.500",
        "split" to "M5 8a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z M14 9a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z M2.500 19c0-3.500 2.400-5.500 5.500-5.500s5.500 2 5.500 5.500M15.500 14c3.300-.500 6 1.400 6 5",
        "fuel" to "M4.500 20.500V5.500a2 2 0 0 1 2-2h5a2 2 0 0 1 2 2v15M3 20.500h12M7 7.500h4v3H7zM13.500 12h1.500a2 2 0 0 1 2 2v2.500a1.700 1.700 0 0 0 3.400 0V9L17 5.800",
        "currency" to "M4 8.500h14.500M15 5l3.500 3.500L15 12M20 15.500H5.500M9 12l-3.500 3.500L9 19",
        "natural" to "M4 5h16v11.500h-9L6.500 20.500v-4H4zM8 9h8M8 12.500h5",
        "age" to "M4 20.500v-7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v7M3 20.500h18M4 16c2 1.700 3.500 1.700 5.300 0 1.800 1.700 3.600 1.700 5.400 0 1.800 1.700 3.300 1.700 5.300 0M12 11.500V8M12 5.500c-1.200-1 0-2 0-2.500 0 .500 1.200 1.500 0 2.500",
        "dates" to "M6.5 5h11a3 3 0 0 1 3 3v9.5a3 3 0 0 1 -3 3h-11a3 3 0 0 1 -3 -3v-9.5a3 3 0 0 1 3 -3z M3.500 9.500h17M8 3v3.500M16 3v3.500M7.500 15h9M9.500 13l-2 2 2 2M14.500 13l2 2-2 2",
        "units" to "M2.500 8.500h19v7h-19zM6.500 8.500v3M10.200 8.500v4M13.900 8.500v3M17.600 8.500v4",
        "time" to "M4.2 13a7.8 7.8 0 1 0 15.6 0a7.8 7.8 0 1 0 -15.6 0z M12 8.500V13l3 2M9.500 2.800h5",
        "percentage" to "m18 5.500-12 13 M4.5 7.3a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z M13.9 16.7a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z",
        "bmi" to "M7.5 4h9a4 4 0 0 1 4 4v8.5a4 4 0 0 1 -4 4h-9a4 4 0 0 1 -4 -4v-8.5a4 4 0 0 1 4 -4z M7.500 11.500a5 5 0 0 1 9 0zM12 11.500l1.500-2.300",
        "fractions" to "M5 12h14M10.500 5l1.500-1v5M10 15h4l-4 5h4",
        "equations" to "M4 7.500l6 8M10 7.500l-6 8M14 10h6.500M14 14h6.500",
        "statistics" to "M3.500 20.500h17M6.500 17v-5M10.200 17V7M13.900 17V4M17.600 17v-7",
        "ratio" to "M4.5 7h3.5a1.5 1.5 0 0 1 1.5 1.5v7a1.5 1.5 0 0 1 -1.5 1.5h-3.5a1.5 1.5 0 0 1 -1.5 -1.5v-7a1.5 1.5 0 0 1 1.5 -1.5z M16 4h3.5a1.5 1.5 0 0 1 1.5 1.5v13a1.5 1.5 0 0 1 -1.5 1.5h-3.5a1.5 1.5 0 0 1 -1.5 -1.5v-13a1.5 1.5 0 0 1 1.5 -1.5z M11.4 10a0.6 0.6 0 1 0 1.2 0a0.6 0.6 0 1 0 -1.2 0z M11.4 14a0.6 0.6 0 1 0 1.2 0a0.6 0.6 0 1 0 -1.2 0z",
        "bases" to "M6.7 4h0.1a2.7 2.7 0 0 1 2.7 2.7v1.6a2.7 2.7 0 0 1 -2.7 2.7h-0.1a2.7 2.7 0 0 1 -2.7 -2.7v-1.6a2.7 2.7 0 0 1 2.7 -2.7z M14 5.500 16.500 4v7M7 13.500V20.500M4.800 15 7 13.500 M16.7 13.5h0.1a2.7 2.7 0 0 1 2.7 2.7v1.6a2.7 2.7 0 0 1 -2.7 2.7h-0.1a2.7 2.7 0 0 1 -2.7 -2.7v-1.6a2.7 2.7 0 0 1 2.7 -2.7z",
    )
}
