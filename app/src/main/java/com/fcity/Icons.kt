package com.fcity

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * SVG-иконки игры. Каждая строка — атрибут d элемента <path> в поле 24×24,
 * заливка по правилу evenodd (внутренние контуры становятся отверстиями).
 */
object Icons {
    private fun svg(vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(
            defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
        )
        for (d in paths) {
            builder.addPath(addPathNodes(d), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        }
        return builder.build()
    }

    val Pause = svg("M6 5h4v14H6zM14 5h4v14h-4z")
    val Play = svg("M8 5l11 7-11 7z")
    val Fast = svg("M3 6l9 6-9 6zM12 6l9 6-9 6z")
    val Percent = svg(
        "M4 18.6L18.6 4 20 5.400 5.400 20z",
        "M7 4a3 3 0 1 0 0 6a3 3 0 1 0 0-6zM7 6a1 1 0 1 1 0 2a1 1 0 1 1 0-2z",
        "M17 14a3 3 0 1 0 0 6a3 3 0 1 0 0-6zM17 16a1 1 0 1 1 0 2a1 1 0 1 1 0-2z",
    )
    val Menu = svg("M3 6h18v2H3zM3 11h18v2H3zM3 16h18v2H3z")
    val RotateLeft = svg("M12 5a7 7 0 1 1-7 7h2.2a4.8 4.8 0 1 0 4.8-4.8z", "M12.5 2v8L7 6z")
    val RotateRight = svg("M12 5a7 7 0 1 0 7 7h-2.2a4.8 4.8 0 1 1-4.8-4.8z", "M11.5 2v8L17 6z")
    val TiltUp = svg("M12 5l7 7-1.6 1.6L12 8.2l-5.4 5.4L5 12z", "M5 17h14v2H5z")
    val TiltDown = svg("M12 15l7-7-1.6-1.6L12 11.800 6.6 6.4 5 8z", "M5 17h14v2H5z")
    val Move = svg("M12 2l3.500 4H13v5h5V8.500l4 3.500-4 3.500V13h-5v5h2.500L12 22l-3.500-4H11v-5H6v2.500L2 12l4-3.500V11h5V6H8.500z")
    val Road = svg("M7 3h3L8 21H3zM14 3h3l4 18h-5zM11 4h2v4h-2zM11 10h2v4h-2zM11 16h2v4h-2z")
    val House = svg("M12 3l10 9h-3v9h-5v-6h-4v6H5v-9H2z")
    val Shop = svg("M4 4h16l2 5a3 3 0 0 1-5 2a3 3 0 0 1-5 0a3 3 0 0 1-5 0a3 3 0 0 1-5-2z", "M4 13h16v8h-6v-5h-4v5H4z")
    val Factory = svg("M3 21V10l6 4v-4l6 4V3h5l1 18zM6 16v2h2v-2zM11 16v2h2v-2zM16 16v2h2v-2z")
    val Bolt = svg("M13 2L4 14h6l-1 8 9-12h-6z")
    val Drop = svg("M12 2.500C12 2.500 5 10.500 5 15a7 7 0 0 0 14 0C19 10.500 12 2.500 12 2.500z")
    val Tree = svg("M12 2l6 8h-3l5 7h-7v5h-2v-5H4l5-7H6z")
    val FireTruck = svg(
        "M2 8h12v9H2zM15 10h4l3 4v3h-7z",
        "M3 4h13v1.500H3z",
        "M6 16a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5zM17.500 16a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5z",
    )
    val Shield = svg("M12 2l8 3v6c0 5-3.500 9-8 11c-4.500-2-8-6-8-11V5zM12 7l-1.400 3.100-3.300.4 2.500 2.200-.7 3.300 2.900-1.700 2.900 1.700-.7-3.300 2.500-2.200-3.300-.4z")
    val School = svg("M12 3l11 6-11 6L1 9z", "M5 13.500l7 3.800 7-3.800V18l-7 3.500L5 18z")
    val Hospital = svg("M4 3h16a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM10 7v3H7v4h3v3h4v-3h3v-4h-3V7z")
    val Bulldozer = svg(
        "M4 5h7l2 6h3v5H3v-5h1zM6 7v4h4.600L9.400 7z",
        "M4 17h11a2.500 2.500 0 0 1 0 5H4a2.500 2.500 0 0 1 0-5z",
        "M19 9h2v9h2v2h-4z",
    )
    val Wallet = svg("M3 5h15v3h3v12H3zM15 12.500a1.500 1.500 0 1 0 0 3h3v-3z")
    val People = svg(
        "M9 4a3.500 3.500 0 1 0 0 7a3.500 3.500 0 1 0 0-7zM2 20c0-4 3-7 7-7s7 3 7 7z",
        "M17 6a3 3 0 1 0 0 6a3 3 0 1 0 0-6zM17.500 13.500c3 .3 4.500 2.800 4.500 6.500h-4.500c0-2.600-.8-4.700-2.300-6.100z",
    )
    val Smile = svg("M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20zM8.500 8a1.500 1.500 0 1 0 0 3a1.500 1.500 0 1 0 0-3zM15.500 8a1.500 1.500 0 1 0 0 3a1.500 1.500 0 1 0 0-3zM7 14c1 2.500 2.800 3.800 5 3.800s4-1.300 5-3.800z")
    val Star = svg("M12 2l3 6.500 7 .8-5.200 4.800 1.400 6.900-6.200-3.500L5.800 21l1.400-6.900L2 9.300l7-.8z")
    val Calendar = svg("M7 2h2v2h6V2h2v2h4v17H3V4h4zM5 10v9h14v-9z", "M7 12h4v4H7z")
    val Flag = svg("M5 3h2v1h13l-3 4.500 3 4.500H7v9H5z")
    val Flame = svg("M13 2c1 4 6 6.500 6 12a7 7 0 0 1-14 0c0-3 1.500-5 3-6.500c.2 2 1 3.200 2.200 3.700C9.500 7.500 11 4 13 2zM12 14c-1.500 1.500-2.500 2.600-2.500 4a2.500 2.500 0 0 0 5 0c0-1.400-1-2.500-2.500-4z")
    val Check = svg("M9 16.500L4.500 12 3 13.500 9 19.500 21 7.500 19.500 6z")
    val Info = svg("M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20zM11 6.500h2v2.200h-2zM11 10.500h2v7h-2z")
    val Lock = svg("M7 10V7a5 5 0 0 1 10 0v3h2v12H5V10zM9 10h6V7a3 3 0 0 0-6 0z")
    val Add = svg("M11 4h2v7h7v2h-7v7h-2v-7H4v-2h7z")
    val Trophy = svg("M7 3h10v2h4v3a5 5 0 0 1-4.300 4.900A5 5 0 0 1 13 15.900V18h4v3H7v-3h4v-2.100a5 5 0 0 1-3.700-3A5 5 0 0 1 3 8V5h4zM5 7v1a3 3 0 0 0 2 2.800V7zM17 7v3.800A3 3 0 0 0 19 8V7z")

    fun of(kind: Kind): ImageVector = when (kind) {
        Kind.EMPTY -> Info
        Kind.ROAD -> Road
        Kind.RES -> House
        Kind.COM -> Shop
        Kind.IND -> Factory
        Kind.POWER -> Bolt
        Kind.PUMP -> Drop
        Kind.PARK -> Tree
        Kind.FIRE -> FireTruck
        Kind.POLICE -> Shield
        Kind.SCHOOL -> School
        Kind.HOSPITAL -> Hospital
    }

    fun of(type: EventType): ImageVector = when (type) {
        EventType.INFO -> Info
        EventType.FIRE -> Flame
        EventType.EXTINGUISHED -> FireTruck
        EventType.LEVEL -> Star
        EventType.QUEST -> Check
        EventType.BUDGET -> Wallet
    }
}
