package com.selios.reend.components.icons

import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndIconsTest {

    private val icons = mapOf(
        "Sun" to ReEndIcons.Sun,
        "Moon" to ReEndIcons.Moon,
        "X" to ReEndIcons.X,
        "Plus" to ReEndIcons.Plus,
        "Minus" to ReEndIcons.Minus,
        "ArrowRight" to ReEndIcons.ArrowRight,
        "ArrowLeft" to ReEndIcons.ArrowLeft,
        "ArrowUp" to ReEndIcons.ArrowUp,
        "ChevronDown" to ReEndIcons.ChevronDown,
        "ChevronUp" to ReEndIcons.ChevronUp,
        "ChevronLeft" to ReEndIcons.ChevronLeft,
        "ChevronRight" to ReEndIcons.ChevronRight,
        "Search" to ReEndIcons.Search,
        "Check" to ReEndIcons.Check,
        "Copy" to ReEndIcons.Copy,
        "Eye" to ReEndIcons.Eye,
        "EyeOff" to ReEndIcons.EyeOff,
        "Menu" to ReEndIcons.Menu,
        "Play" to ReEndIcons.Play,
        "AlertTriangle" to ReEndIcons.AlertTriangle,
        "Crosshair" to ReEndIcons.Crosshair,
        "Terminal" to ReEndIcons.Terminal,
        "RotateCcw" to ReEndIcons.RotateCcw,
        "Share2" to ReEndIcons.Share2,
        "ExternalLink" to ReEndIcons.ExternalLink,
        "Loader" to ReEndIcons.Loader,
        "Info" to ReEndIcons.Info,
        "CircleCheck" to ReEndIcons.CircleCheck,
        "CircleX" to ReEndIcons.CircleX,
        "CircleAlert" to ReEndIcons.CircleAlert,
        "Shield" to ReEndIcons.Shield,
        "Zap" to ReEndIcons.Zap,
        "Radio" to ReEndIcons.Radio,
        "Activity" to ReEndIcons.Activity,
        "Wifi" to ReEndIcons.Wifi,
        "Lock" to ReEndIcons.Lock,
        "Mail" to ReEndIcons.Mail,
        "Pause" to ReEndIcons.Pause,
        "Volume2" to ReEndIcons.Volume2,
        "AlertOctagon" to ReEndIcons.AlertOctagon,
        "BarChart3" to ReEndIcons.BarChart3,
        "BookOpen" to ReEndIcons.BookOpen,
        "Box" to ReEndIcons.Box,
        "Code2" to ReEndIcons.Code2,
        "FileJson" to ReEndIcons.FileJson,
        "FileText" to ReEndIcons.FileText,
        "Github" to ReEndIcons.Github,
        "Layers" to ReEndIcons.Layers,
        "LayoutGrid" to ReEndIcons.LayoutGrid,
        "MessageSquare" to ReEndIcons.MessageSquare,
        "Monitor" to ReEndIcons.Monitor,
        "MonitorSmartphone" to ReEndIcons.MonitorSmartphone,
        "MousePointerClick" to ReEndIcons.MousePointerClick,
        "Palette" to ReEndIcons.Palette,
        "Smartphone" to ReEndIcons.Smartphone,
        "Sparkles" to ReEndIcons.Sparkles,
        "Target" to ReEndIcons.Target,
        "WifiOff" to ReEndIcons.WifiOff,
    )

    @Test
    fun `every icon uses the lucide 24 by 24 viewport`() {
        icons.forEach { (name, icon) ->
            assertEquals(name, icon.name)
            assertEquals(24f, icon.defaultWidth.value, 0f)
            assertEquals(24f, icon.defaultHeight.value, 0f)
            assertEquals(24f, icon.viewportWidth, 0f)
            assertEquals(24f, icon.viewportHeight, 0f)
        }
    }

    @Test
    fun `every icon contains stroked paths`() {
        icons.forEach { (name, icon) ->
            assertTrue("$name should have paths", icon.root.size > 0)
            icon.root.forEach { node ->
                val path = node as VectorPath
                assertEquals("$name stroke width", 2f, path.strokeLineWidth, 0f)
                assertTrue("$name path data", path.pathData.isNotEmpty())
            }
        }
    }
}
