package com.selios.reend.components.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Set único de iconos de trazo equivalentes a los de `lucide-react`.
 *
 * La geometría es la de lucide: viewport 24×24, `stroke-width` 2 y extremos/uniones
 * redondeados. El trazo se declara en negro y `Icon(tint = …)` lo recolorea, igual que
 * el `currentColor` de lucide. Los componentes deben usar este objeto en lugar de los
 * `Icons.Filled/Outlined` de Material cuando la web pinte un icono lucide.
 *
 * Se mantienen las mismas rutas SVG que la web para que el glifo no cambie entre
 * plataformas (X, Sun, Moon, Plus, Minus, flechas, chevrons, Search, etc.).
 */
object ReEndIcons {

    /** lucide `sun`: círculo central y ocho rayos. */
    val Sun: ImageVector by lazy {
        lucideIcon(
            "Sun",
            "M16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0",
            "M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41",
            "M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41",
        )
    }

    /** lucide `moon`: medialuna. */
    val Moon: ImageVector by lazy {
        lucideIcon(
            "Moon",
            "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803" +
                "a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401",
        )
    }

    /** lucide `x`: aspa de 12×12. */
    val X: ImageVector by lazy {
        lucideIcon("X", "M18 6 6 18", "m6 6 12 12")
    }

    /** lucide `plus`. */
    val Plus: ImageVector by lazy {
        lucideIcon("Plus", "M5 12h14", "M12 5v14")
    }

    /** lucide `minus`. */
    val Minus: ImageVector by lazy {
        lucideIcon("Minus", "M5 12h14")
    }

    /** lucide `arrow-right`. */
    val ArrowRight: ImageVector by lazy {
        lucideIcon("ArrowRight", "M5 12h14", "m12 5 7 7-7 7")
    }

    /** lucide `arrow-left`. */
    val ArrowLeft: ImageVector by lazy {
        lucideIcon("ArrowLeft", "m12 19-7-7 7-7", "M19 12H5")
    }

    /** lucide `arrow-up`. */
    val ArrowUp: ImageVector by lazy {
        lucideIcon("ArrowUp", "m5 12 7-7 7 7", "M12 19V5")
    }

    /** lucide `chevron-down`. */
    val ChevronDown: ImageVector by lazy {
        lucideIcon("ChevronDown", "m6 9 6 6 6-6")
    }

    /** lucide `chevron-up`. */
    val ChevronUp: ImageVector by lazy {
        lucideIcon("ChevronUp", "m18 15-6-6-6 6")
    }

    /** lucide `chevron-left`. */
    val ChevronLeft: ImageVector by lazy {
        lucideIcon("ChevronLeft", "m15 18-6-6 6-6")
    }

    /** lucide `chevron-right`. */
    val ChevronRight: ImageVector by lazy {
        lucideIcon("ChevronRight", "m9 18 6-6-6-6")
    }

    /** lucide `search`: lupa. */
    val Search: ImageVector by lazy {
        lucideIcon(
            "Search",
            "m21 21-4.34-4.34",
            "M19 11a8 8 0 1 1-16 0 8 8 0 1 1 16 0",
        )
    }

    /** lucide `check`. */
    val Check: ImageVector by lazy {
        lucideIcon("Check", "M20 6 9 17l-5-5")
    }

    /** lucide `copy`: dos hojas superpuestas. */
    val Copy: ImageVector by lazy {
        lucideIcon(
            "Copy",
            "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2Z",
            "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
        )
    }

    /** lucide `eye`. */
    val Eye: ImageVector by lazy {
        lucideIcon(
            "Eye",
            "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696" +
                " 10.75 10.75 0 0 1-19.876 0",
            "M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
        )
    }

    /** lucide `eye-off`. */
    val EyeOff: ImageVector by lazy {
        lucideIcon(
            "EyeOff",
            "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696" +
                " 10.747 10.747 0 0 1-1.444 2.49",
            "M14.084 14.158a3 3 0 0 1-4.242-4.242",
            "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696" +
                " 10.75 10.75 0 0 1 4.446-5.143",
            "m2 2 20 20",
        )
    }

    /** lucide `menu`: tres líneas. */
    val Menu: ImageVector by lazy {
        lucideIcon("Menu", "M4 5h16M4 12h16M4 19h16")
    }

    /** lucide `play`. */
    val Play: ImageVector by lazy {
        lucideIcon(
            "Play",
            "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7" +
                "A2 2 0 0 1 5 19z",
        )
    }

    /** lucide `triangle-alert` (`AlertTriangle` en la web). */
    val AlertTriangle: ImageVector by lazy {
        lucideIcon(
            "AlertTriangle",
            "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3",
            "M12 9v4",
            "M12 17h.01",
        )
    }

    /** lucide `crosshair`. */
    val Crosshair: ImageVector by lazy {
        lucideIcon(
            "Crosshair",
            "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0",
            "M22 12h-4M6 12H2M12 6V2M12 22v-4",
        )
    }

    /** lucide `terminal`. */
    val Terminal: ImageVector by lazy {
        lucideIcon("Terminal", "M12 19h8", "m4 17 6-6-6-6")
    }

    /** lucide `rotate-ccw`. */
    val RotateCcw: ImageVector by lazy {
        lucideIcon(
            "RotateCcw",
            "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
            "M3 3v5h5",
        )
    }

    /** lucide `share-2`. */
    val Share2: ImageVector by lazy {
        lucideIcon(
            "Share2",
            "M21 5a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
            "M9 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
            "M21 19a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
            "m8.59 13.51 6.83 3.98",
            "m15.41 6.51-6.82 3.98",
        )
    }

    /** lucide `external-link`. */
    val ExternalLink: ImageVector by lazy {
        lucideIcon(
            "ExternalLink",
            "M15 3h6v6",
            "M10 14 21 3",
            "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
        )
    }

    /** lucide `loader-circle` (spinner estático). */
    val Loader: ImageVector by lazy {
        lucideIcon("Loader", "M21 12a9 9 0 1 1-6.219-8.56")
    }

    /** lucide `info`. */
    val Info: ImageVector by lazy {
        lucideIcon(
            "Info",
            "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0",
            "M12 16v-4",
            "M12 8h.01",
        )
    }

    /** lucide `circle-check`. */
    val CircleCheck: ImageVector by lazy {
        lucideIcon(
            "CircleCheck",
            "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0",
            "m16 9-5.5 5.5L8 12",
        )
    }

    /** lucide `circle-x`. */
    val CircleX: ImageVector by lazy {
        lucideIcon(
            "CircleX",
            "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0",
            "m15 9-6 6",
            "m9 9 6 6",
        )
    }

    /** lucide `circle-alert`. */
    val CircleAlert: ImageVector by lazy {
        lucideIcon(
            "CircleAlert",
            "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0",
            "M12 8v4",
            "M12 16h.01",
        )
    }

    /** lucide `shield`. */
    val Shield: ImageVector by lazy {
        lucideIcon(
            "Shield",
            "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6" +
                "a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0" +
                "C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
        )
    }

    /** lucide `zap` (`FlashOn` en Material). */
    val Zap: ImageVector by lazy {
        lucideIcon(
            "Zap",
            "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002" +
                "a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9" +
                "A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z",
        )
    }

    /** lucide `radio`. */
    val Radio: ImageVector by lazy {
        lucideIcon(
            "Radio",
            "M16.247 7.761a6 6 0 0 1 0 8.478",
            "M19.075 4.933a10 10 0 0 1 0 14.134",
            "M4.925 19.067a10 10 0 0 1 0-14.134",
            "M7.753 16.239a6 6 0 0 1 0-8.478",
            "M14 12a2 2 0 1 1-4 0 2 2 0 1 1 4 0",
        )
    }

    /** lucide `activity` (`ShowChart` en Material). */
    val Activity: ImageVector by lazy {
        lucideIcon(
            "Activity",
            "M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18" +
                "a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2",
        )
    }

    /** lucide `wifi`. */
    val Wifi: ImageVector by lazy {
        lucideIcon(
            "Wifi",
            "M12 20h.01",
            "M2 8.82a15 15 0 0 1 20 0",
            "M5 12.859a10 10 0 0 1 14 0",
            "M8.5 16.429a5 5 0 0 1 7 0",
        )
    }

    /** lucide `lock`. */
    val Lock: ImageVector by lazy {
        lucideIcon(
            "Lock",
            "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2Z",
            "M7 11V7a5 5 0 0 1 10 0v4",
        )
    }

    /** lucide `mail`. */
    val Mail: ImageVector by lazy {
        lucideIcon(
            "Mail",
            "m22 7-8.991 5.727a2 2 0 0 1-2.009 0L2 7",
            "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z",
        )
    }

    /** lucide `pause`. */
    val Pause: ImageVector by lazy {
        lucideIcon(
            "Pause",
            "M15 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1h-3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z",
            "M6 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z",
        )
    }

    /** lucide `volume-2`. */
    val Volume2: ImageVector by lazy {
        lucideIcon(
            "Volume2",
            "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3" +
                "a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384" +
                "A.705.705 0 0 0 11 19.298z",
            "M16 9a5 5 0 0 1 0 6",
            "M19.364 18.364a9 9 0 0 0 0-12.728",
        )
    }

    /** lucide `octagon-alert` (`AlertOctagon` en la web): octágono con signo de exclamación. */
    val AlertOctagon: ImageVector by lazy {
        lucideIcon(
            "AlertOctagon",
            "M12 16h.01",
            "M12 8v4",
            "M15.312 2a2 2 0 0 1 1.414.586l4.688 4.688A2 2 0 0 1 22 8.688v6.624" +
                "a2 2 0 0 1-.586 1.414l-4.688 4.688a2 2 0 0 1-1.414.586H8.688" +
                "a2 2 0 0 1-1.414-.586l-4.688-4.688A2 2 0 0 1 2 15.312V8.688" +
                "a2 2 0 0 1 .586-1.414l4.688-4.688A2 2 0 0 1 8.688 2z",
        )
    }

    /** lucide `chart-column` (`BarChart3` en la web): ejes y tres columnas. */
    val BarChart3: ImageVector by lazy {
        lucideIcon(
            "BarChart3",
            "M3 3v16a2 2 0 0 0 2 2h16",
            "M18 17V9",
            "M13 17V5",
            "M8 17v-3",
        )
    }

    /** lucide `book-open`: libro abierto de dos páginas. */
    val BookOpen: ImageVector by lazy {
        lucideIcon(
            "BookOpen",
            "M12 7v14",
            "M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5" +
                "a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z",
        )
    }

    /** lucide `box`: caja isométrica cerrada. */
    val Box: ImageVector by lazy {
        lucideIcon(
            "Box",
            "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8" +
                "a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z",
            "m3.3 7 8.7 5 8.7-5",
            "M12 22V12",
        )
    }

    /** lucide `code-xml` (`Code2` en la web): dos chevrons y barra inclinada. */
    val Code2: ImageVector by lazy {
        lucideIcon(
            "Code2",
            "m18 16 4-4-4-4",
            "m6 8-4 4 4 4",
            "m14.5 4-5 16",
        )
    }

    /** lucide `file-json`: documento con llaves `{}`. */
    val FileJson: ImageVector by lazy {
        lucideIcon(
            "FileJson",
            "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z",
            "M14 2v4a2 2 0 0 0 2 2h4",
            "M10 12a1 1 0 0 0-1 1v1a1 1 0 0 1-1 1 1 1 0 0 1 1 1v1a1 1 0 0 0 1 1",
            "M14 18a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1 1 1 0 0 1-1-1v-1a1 1 0 0 0-1-1",
        )
    }

    /** lucide `file-text`: documento con tres líneas de texto. */
    val FileText: ImageVector by lazy {
        lucideIcon(
            "FileText",
            "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z",
            "M14 2v4a2 2 0 0 0 2 2h4",
            "M10 9H8",
            "M16 13H8",
            "M16 17H8",
        )
    }

    /** lucide `github`: silueta del gato de GitHub (marca, sin relleno). */
    val Github: ImageVector by lazy {
        lucideIcon(
            "Github",
            "M15 22v-4a4.8 4.8 0 0 0-1-3.5c3 0 6-2 6-5.5.08-1.25-.27-2.48-1-3.5" +
                ".28-1.15.28-2.35 0-3.5 0 0-1 0-3 1.5-2.64-.5-5.36-.5-8 0C6 2 5 2 5 2" +
                "c-.3 1.15-.3 2.35 0 3.5A5.403 5.403 0 0 0 4 9c0 3.5 3 5.5 6 5.5" +
                "-.39.49-.68 1.05-.85 1.65-.17.6-.22 1.23-.15 1.85v4",
            "M9 18c-4.51 2-5-2-7-2",
        )
    }

    /** lucide `layers`: tres capas apiladas en perspectiva. */
    val Layers: ImageVector by lazy {
        lucideIcon(
            "Layers",
            "m12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91" +
                "a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83Z",
            "m22 17.65-9.17 4.16a2 2 0 0 1-1.66 0L2 17.65",
            "m22 12.65-9.17 4.16a2 2 0 0 1-1.66 0L2 12.65",
        )
    }

    /** lucide `layout-grid`: cuatro celdas cuadradas. */
    val LayoutGrid: ImageVector by lazy {
        lucideIcon(
            "LayoutGrid",
            "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z",
            "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z",
            "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1Z",
            "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1Z",
        )
    }

    /** lucide `message-square`: burbuja de mensaje rectangular. */
    val MessageSquare: ImageVector by lazy {
        lucideIcon(
            "MessageSquare",
            "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z",
        )
    }

    /** lucide `monitor`: pantalla de escritorio con peana. */
    val Monitor: ImageVector by lazy {
        lucideIcon(
            "Monitor",
            "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
            "M8 21h8",
            "M12 17v4",
        )
    }

    /** lucide `monitor-smartphone`: monitor y teléfono emparejados. */
    val MonitorSmartphone: ImageVector by lazy {
        lucideIcon(
            "MonitorSmartphone",
            "M18 8V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h8",
            "M10 19v-3.96 3.15",
            "M7 19h5",
            "M18 12h2a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2Z",
        )
    }

    /** lucide `mouse-pointer-click`: cursor con destellos de clic. */
    val MousePointerClick: ImageVector by lazy {
        lucideIcon(
            "MousePointerClick",
            "M14 4.1 12 6",
            "m5.1 8-2.9-.8",
            "m6 12-1.9 2",
            "M7.2 2.2 8 5.1",
            "M9.037 9.69a.498.498 0 0 1 .653-.653l11 4.5a.5.5 0 0 1-.074.949" +
                "l-4.349 1.041a1 1 0 0 0-.74.739l-1.04 4.35a.5.5 0 0 1-.95.074z",
        )
    }

    /** lucide `palette`: paleta de pintor con cuatro puntos de color. */
    val Palette: ImageVector by lazy {
        lucideIcon(
            "Palette",
            "M13.5 6.5h.01",
            "M17.5 10.5h.01",
            "M8.5 7.5h.01",
            "M6.5 12.5h.01",
            "M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688" +
                " 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125" +
                "a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554" +
                "C21.965 6.012 17.461 2 12 2z",
        )
    }

    /** lucide `smartphone`: teléfono vertical con indicador inferior. */
    val Smartphone: ImageVector by lazy {
        lucideIcon(
            "Smartphone",
            "M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2Z",
            "M12 18h.01",
        )
    }

    /** lucide `sparkles`: destello principal y dos destellos pequeños. */
    val Sparkles: ImageVector by lazy {
        lucideIcon(
            "Sparkles",
            "M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936" +
                "A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5" +
                "A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063" +
                "a2 2 0 0 0-1.437 1.437l-1.582 6.135a.5.5 0 0 1-.963 0z",
            "M20 3v4",
            "M22 5h-4",
            "M4 17v2",
            "M5 18H3",
        )
    }

    /** lucide `target`: diana de tres anillos concéntricos. */
    val Target: ImageVector by lazy {
        lucideIcon(
            "Target",
            "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0",
            "M18 12a6 6 0 1 1-12 0 6 6 0 1 1 12 0",
            "M14 12a2 2 0 1 1-4 0 2 2 0 1 1 4 0",
        )
    }

    /** lucide `wifi-off`: señal Wi-Fi tachada. */
    val WifiOff: ImageVector by lazy {
        lucideIcon(
            "WifiOff",
            "M12 20h.01",
            "M8.5 16.429a5 5 0 0 1 7 0",
            "M5 12.859a10 10 0 0 1 5.17-2.69",
            "M19 12.859a10 10 0 0 0-2.007-1.523",
            "M2 8.82a15 15 0 0 1 4.177-2.643",
            "M22 8.82a15 15 0 0 0-11.288-3.764",
            "m2 2 20 20",
        )
    }
}

/** Construye un `ImageVector` con uno o más `d` de SVG, todos con el trazo lucide. */
private fun lucideIcon(name: String, vararg pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        pathData.forEach { data ->
            addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
