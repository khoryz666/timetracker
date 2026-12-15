package com.khoryz666.waypoint.ui.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun strokeIcon(name: String, path: String, width: Float = 1.75f): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            addPathNodes(path),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()

// Icon paths copied from the approved wireframes (rule 5).
val NavTodayIcon = strokeIcon("Today", "M4 11l8-7 8 7v9H4z", 2.2f)
val NavRouteIcon = strokeIcon("Route", "M6 20c0-6 12-6 12-12M6 20h.01M18 5v3", 2.2f)
val NavLogIcon = strokeIcon("Log", "M12 5v14M5 12h14", 2.2f)
val NavCoachIcon = strokeIcon("Coach", "M4 5h16v11H9l-5 4z", 2.2f)
val NavLifeIcon = strokeIcon("Life", "M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z", 2.2f)
val ArrowUpIcon = strokeIcon("ArrowUp", "M12 19V5M6 11l6-6 6 6")
val PlusIcon = strokeIcon("Plus", "M12 5v14M5 12h14")
val BackIcon = strokeIcon("Back", "M15 5l-7 7 7 7")
val CheckIcon = strokeIcon("Check", "M5 12.5l4.5 4.5L19 7.5")
val SettingsIcon = strokeIcon("Settings", "M4 7h10M18 7h2M4 17h2M10 17h10M14 5v4M6 15v4")
val LockIcon = strokeIcon("Lock", "M6 11V8a6 6 0 0 1 12 0v3M5 11h14v9H5z")
val CloseIcon = strokeIcon("Close", "M6 6l12 12M18 6L6 18", 2f)
val ChevronRightIcon = strokeIcon("Chevron", "M9 5l7 7-7 7", 2f)
val PersonIcon = strokeIcon("Person", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 20c0-4 16-4 16 0")
val PhoneIcon = strokeIcon("Phone", "M8 3h8v18H8zM11 18h2")
val ChatIcon = strokeIcon("Chat", "M4 5h16v12H8l-4 3z")
val SlidersIcon = strokeIcon("Sliders", "M4 7h10M18 7h2M4 17h2M10 17h10M14 5v4M6 15v4")
