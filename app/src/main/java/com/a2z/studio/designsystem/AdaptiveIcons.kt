package com.a2z.studio.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Single geometric icon family for Adaptive Depth: 24x24 viewport, 1.85dp rounded stroke.
 * Avoids emoji icons and keeps APK lean (no material-icons-extended dependency).
 */
object AdaptiveIcons {
    private fun icon(
        name: String,
        strokeWidth: Float = 1.85f,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.stroke(
        width: Float = 1.85f,
        builder: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = builder
        )
    }

    private fun ImageVector.Builder.dot(cx: Float, cy: Float, r: Float = 1.2f) {
        path(fill = SolidColor(Color.Black)) {
            moveTo(cx - r, cy)
            arcToRelative(r, r, 0f, true, false, r * 2, 0f)
            arcToRelative(r, r, 0f, true, false, -r * 2, 0f)
        }
    }

    private fun PathBuilder.roundedRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        quadTo(x + w, y, x + w, y + r)
        lineTo(x + w, y + h - r)
        quadTo(x + w, y + h, x + w - r, y + h)
        lineTo(x + r, y + h)
        quadTo(x, y + h, x, y + h - r)
        lineTo(x, y + r)
        quadTo(x, y, x + r, y)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, true, false, r * 2, 0f)
        arcToRelative(r, r, 0f, true, false, -r * 2, 0f)
    }

    val BrandMark: ImageVector by lazy {
        icon("BrandMark") {
            stroke(2.4f) {
                moveTo(5f, 18f); lineTo(12f, 5f); lineTo(19f, 18f)
                moveTo(8f, 13.5f); lineTo(16f, 13.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") { stroke(2.1f) { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) } }
    }

    val Search: ImageVector by lazy {
        icon("Search") { stroke { circle(11f, 11f, 7f); moveTo(20f, 20f); lineTo(16.2f, 16.2f) } }
    }

    val Video: ImageVector by lazy {
        icon("Video") {
            stroke {
                roundedRect(3f, 6f, 13f, 12f, 3f)
                moveTo(16f, 10f); lineTo(21f, 7f); lineTo(21f, 17f); lineTo(16f, 14f)
            }
        }
    }

    val Image: ImageVector by lazy {
        icon("Image") {
            stroke {
                roundedRect(3f, 4f, 18f, 16f, 3f)
                circle(8.5f, 9.5f, 1.5f)
                moveTo(21f, 15.5f); lineTo(16.5f, 11f); lineTo(7.5f, 20f)
            }
        }
    }

    val Audio: ImageVector by lazy {
        icon("Audio") {
            stroke {
                moveTo(4f, 10f); lineTo(4f, 14f)
                moveTo(8f, 7f); lineTo(8f, 17f)
                moveTo(12f, 4f); lineTo(12f, 20f)
                moveTo(16f, 8f); lineTo(16f, 16f)
                moveTo(20f, 11f); lineTo(20f, 13f)
            }
        }
    }

    val Document: ImageVector by lazy {
        icon("Document") {
            stroke {
                moveTo(7f, 3f); lineTo(14f, 3f); lineTo(19f, 8f); lineTo(19f, 19.5f)
                quadTo(19f, 21f, 17.5f, 21f); lineTo(6.5f, 21f)
                quadTo(5f, 21f, 5f, 19.5f); lineTo(5f, 4.5f); quadTo(5f, 3f, 7f, 3f)
                moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f)
                moveTo(9f, 13f); lineTo(15f, 13f)
                moveTo(9f, 17f); lineTo(13f, 17f)
            }
        }
    }

    val Archive: ImageVector by lazy {
        icon("Archive") {
            stroke {
                roundedRect(3f, 4f, 18f, 5f, 1.5f)
                moveTo(5f, 9f); lineTo(5f, 18f); quadTo(5f, 20f, 7f, 20f)
                lineTo(17f, 20f); quadTo(19f, 20f, 19f, 18f); lineTo(19f, 9f)
                moveTo(10f, 13.5f); lineTo(14f, 13.5f)
            }
        }
    }

    val Home: ImageVector by lazy {
        icon("Home") {
            stroke {
                moveTo(4f, 10.5f); lineTo(12f, 4f); lineTo(20f, 10.5f)
                lineTo(20f, 19f); quadTo(20f, 21f, 18f, 21f)
                lineTo(14.5f, 21f); lineTo(14.5f, 15f); lineTo(9.5f, 15f); lineTo(9.5f, 21f)
                lineTo(6f, 21f); quadTo(4f, 21f, 4f, 19f); close()
            }
        }
    }

    val Grid: ImageVector by lazy {
        icon("Grid") {
            stroke {
                roundedRect(3.5f, 3.5f, 7f, 7f, 2f)
                roundedRect(13.5f, 3.5f, 7f, 7f, 2f)
                roundedRect(3.5f, 13.5f, 7f, 7f, 2f)
                roundedRect(13.5f, 13.5f, 7f, 7f, 2f)
            }
        }
    }

    val Queue: ImageVector by lazy {
        icon("Queue") {
            stroke {
                moveTo(4f, 7f); lineTo(16f, 7f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(13f, 17f)
                circle(18.5f, 17f, 2f)
            }
        }
    }

    val History: ImageVector by lazy {
        icon("History") {
            stroke {
                moveTo(3.5f, 12f)
                arcToRelative(8.5f, 8.5f, 0f, true, false, 2.6f, -6.2f)
                lineTo(3.5f, 8.2f)
                moveTo(3.5f, 3.5f); lineTo(3.5f, 8.2f); lineTo(8.2f, 8.2f)
                moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15.2f, 14f)
            }
        }
    }

    val Back: ImageVector by lazy {
        icon("Back") { stroke(2f) { moveTo(15f, 18f); lineTo(9f, 12f); lineTo(15f, 6f) } }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") { stroke(2f) { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) } }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") { stroke(2f) { moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f) } }
    }

    val ArrowRight: ImageVector by lazy {
        icon("ArrowRight") { stroke(2f) { moveTo(5f, 12f); lineTo(19f, 12f); moveTo(14f, 7f); lineTo(19f, 12f); lineTo(14f, 17f) } }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            stroke {
                moveTo(4f, 12f); lineTo(4f, 19f); quadTo(4f, 21f, 6f, 21f)
                lineTo(18f, 21f); quadTo(20f, 21f, 20f, 19f); lineTo(20f, 12f)
                moveTo(12f, 15f); lineTo(12f, 3f)
                moveTo(8f, 7f); lineTo(12f, 3f); lineTo(16f, 7f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        icon("Folder") {
            stroke {
                moveTo(3f, 7f); quadTo(3f, 5f, 5f, 5f); lineTo(9f, 5f); lineTo(11f, 7f)
                lineTo(19f, 7f); quadTo(21f, 7f, 21f, 9f); lineTo(21f, 17.5f)
                quadTo(21f, 19.5f, 19f, 19.5f); lineTo(5f, 19.5f); quadTo(3f, 19.5f, 3f, 17.5f); close()
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            stroke {
                moveTo(12f, 20f); lineTo(21f, 20f)
                moveTo(16.5f, 3.5f); lineTo(20.5f, 7.5f); lineTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f); close()
            }
        }
    }

    val Open: ImageVector by lazy {
        icon("Open") {
            stroke {
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f)
                moveTo(20f, 4f); lineTo(11f, 13f)
                moveTo(18f, 14f); lineTo(18f, 19f); quadTo(18f, 20.5f, 16.5f, 20.5f)
                lineTo(5.5f, 20.5f); quadTo(4f, 20.5f, 4f, 19f); lineTo(4f, 7.5f)
                quadTo(4f, 6f, 5.5f, 6f); lineTo(10f, 6f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            stroke {
                circle(12f, 12f, 3.2f)
                moveTo(12f, 3f); lineTo(12f, 5.2f)
                moveTo(12f, 18.8f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5.2f, 12f)
                moveTo(18.8f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") { stroke(2.3f) { moveTo(5f, 12.5f); lineTo(9.5f, 17f); lineTo(19f, 7f) } }
    }

    val Close: ImageVector by lazy {
        icon("Close") { stroke(2f) { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) } }
    }

    val Bolt: ImageVector by lazy {
        icon("Bolt") {
            stroke { moveTo(13f, 2.5f); lineTo(4.5f, 13.5f); lineTo(11.5f, 13.5f); lineTo(10.5f, 21.5f); lineTo(19.5f, 10.5f); lineTo(12.5f, 10.5f); close() }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            stroke {
                roundedRect(4.5f, 11f, 15f, 9.5f, 2.5f)
                moveTo(8f, 11f); lineTo(8f, 7.5f); arcToRelative(4f, 4f, 0f, false, true, 8f, 0f); lineTo(16f, 11f)
            }
        }
    }

    val Alert: ImageVector by lazy {
        icon("Alert") {
            stroke {
                moveTo(12f, 9f); lineTo(12f, 13.2f)
                moveTo(10.3f, 4.2f); lineTo(2.7f, 17.8f)
                quadTo(1.8f, 19.5f, 3.8f, 19.5f); lineTo(20.2f, 19.5f)
                quadTo(22.2f, 19.5f, 21.3f, 17.8f); lineTo(13.7f, 4.2f)
                quadTo(12f, 2.4f, 10.3f, 4.2f)
            }
            dot(12f, 16.4f, 0.95f)
        }
    }

    val Sliders: ImageVector by lazy {
        icon("Sliders") {
            stroke {
                moveTo(4f, 6f); lineTo(20f, 6f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 18f); lineTo(20f, 18f)
            }
            dot(8.5f, 6f, 2f)
            dot(15.5f, 12f, 2f)
            dot(10f, 18f, 2f)
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") { stroke(2.1f) { moveTo(9f, 6f); lineTo(9f, 18f); moveTo(15f, 6f); lineTo(15f, 18f) } }
    }

    val Play: ImageVector by lazy {
        icon("Play") { stroke { moveTo(7f, 5f); lineTo(19f, 12f); lineTo(7f, 19f); close() } }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            stroke {
                moveTo(20f, 12f); arcToRelative(8f, 8f, 0f, true, true, -2.3f, -5.7f)
                lineTo(20f, 8.5f)
                moveTo(20f, 3.5f); lineTo(20f, 8.5f); lineTo(15f, 8.5f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        icon("Pin") {
            stroke {
                moveTo(12f, 17f); lineTo(12f, 22f)
                moveTo(7f, 4f); lineTo(17f, 4f); lineTo(16f, 10f); lineTo(19f, 14f); lineTo(5f, 14f); lineTo(8f, 10f); close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            stroke {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
                moveTo(6.5f, 7f); lineTo(7.5f, 19.5f); quadTo(7.6f, 21f, 9f, 21f)
                lineTo(15f, 21f); quadTo(16.4f, 21f, 16.5f, 19.5f); lineTo(17.5f, 7f)
            }
        }
    }

    val Hash: ImageVector by lazy {
        icon("Hash") {
            stroke {
                moveTo(4f, 9f); lineTo(20f, 9f)
                moveTo(4f, 15f); lineTo(20f, 15f)
                moveTo(10f, 3f); lineTo(8f, 21f)
                moveTo(16f, 3f); lineTo(14f, 21f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            stroke {
                roundedRect(9f, 9f, 11f, 11f, 2.2f)
                moveTo(5f, 15f); lineTo(4f, 15f); quadTo(3f, 15f, 3f, 14f)
                lineTo(3f, 5f); quadTo(3f, 3.5f, 4.5f, 3.5f); lineTo(14f, 3.5f)
                quadTo(15f, 3.5f, 15f, 4.5f); lineTo(15f, 6f)
            }
        }
    }

    val Info: ImageVector by lazy {
        icon("Info") {
            stroke { circle(12f, 12f, 9f); moveTo(12f, 11f); lineTo(12f, 16.5f) }
            dot(12f, 7.6f, 0.95f)
        }
    }

    val Crop: ImageVector by lazy {
        icon("Crop") {
            stroke {
                moveTo(7f, 3f); lineTo(7f, 17f); lineTo(21f, 17f)
                moveTo(3f, 7f); lineTo(17f, 7f); lineTo(17f, 21f)
            }
        }
    }

    val Rotate: ImageVector by lazy {
        icon("Rotate") {
            stroke {
                moveTo(20f, 11f); arcToRelative(8f, 8f, 0f, true, false, -2.5f, 6.2f)
                moveTo(20f, 4f); lineTo(20f, 11f); lineTo(13f, 11f)
            }
        }
    }

    val Scissors: ImageVector by lazy {
        icon("Scissors") {
            stroke {
                circle(6.5f, 6.5f, 2.5f)
                circle(6.5f, 17.5f, 2.5f)
                moveTo(8.5f, 8.2f); lineTo(20f, 18.5f)
                moveTo(8.5f, 15.8f); lineTo(20f, 5.5f)
            }
        }
    }

    val Merge: ImageVector by lazy {
        icon("Merge") {
            stroke {
                moveTo(6f, 4f); lineTo(6f, 9f); lineTo(12f, 14f); lineTo(12f, 20f)
                moveTo(18f, 4f); lineTo(18f, 9f); lineTo(12f, 14f)
                moveTo(8.5f, 17f); lineTo(12f, 20.5f); lineTo(15.5f, 17f)
            }
        }
    }

    val Split: ImageVector by lazy {
        icon("Split") {
            stroke {
                moveTo(12f, 20f); lineTo(12f, 12f); lineTo(6f, 6f)
                moveTo(12f, 12f); lineTo(18f, 6f)
                moveTo(6f, 10f); lineTo(6f, 6f); lineTo(10f, 6f)
                moveTo(14f, 6f); lineTo(18f, 6f); lineTo(18f, 10f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            stroke {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 12f)
                quadTo(19f, 17.5f, 12f, 21f); quadTo(5f, 17.5f, 5f, 12f)
                lineTo(5f, 6f); close()
                moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15.5f, 9.5f)
            }
        }
    }

    val Thermometer: ImageVector by lazy {
        icon("Thermometer") {
            stroke {
                moveTo(10f, 14.5f); lineTo(10f, 6f); arcToRelative(2f, 2f, 0f, false, true, 4f, 0f); lineTo(14f, 14.5f)
                arcToRelative(4f, 4f, 0f, true, true, -4f, 0f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            stroke {
                moveTo(4f, 16f); lineTo(4f, 19f); quadTo(4f, 20.5f, 5.5f, 20.5f)
                lineTo(18.5f, 20.5f); quadTo(20f, 20.5f, 20f, 19f); lineTo(20f, 16f)
                moveTo(12f, 4f); lineTo(12f, 15f)
                moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
            }
        }
    }

    val Compress: ImageVector by lazy {
        icon("Compress") {
            stroke {
                moveTo(4f, 10f); lineTo(9.5f, 10f); lineTo(9.5f, 4.5f)
                moveTo(9.2f, 9.8f); lineTo(4f, 4.5f)
                moveTo(20f, 14f); lineTo(14.5f, 14f); lineTo(14.5f, 19.5f)
                moveTo(14.8f, 14.2f); lineTo(20f, 19.5f)
            }
        }
    }

    val Convert: ImageVector by lazy {
        icon("Convert") {
            stroke {
                moveTo(5f, 8.5f); lineTo(19f, 8.5f)
                moveTo(15.2f, 4.8f); lineTo(19f, 8.5f); lineTo(15.2f, 12.2f)
                moveTo(19f, 15.5f); lineTo(5f, 15.5f)
                moveTo(8.8f, 11.8f); lineTo(5f, 15.5f); lineTo(8.8f, 19.2f)
            }
        }
    }
}
