package lk.ac.cmb.ucsc.ugvlecompanion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight inline vector icons so we keep the diagnostic APK small without
 * pulling in the full material-icons-extended artifact.
 */
object DiagnosticIcons {

    val Menu: ImageVector by lazy {
        icon("Menu") {
            strokePath("M3,6 H21 M3,12 H21 M3,18 H21")
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("MoreVert") {
            fillPath("M12,6.5 A1.5,1.5 0 1,1 11.99,6.5 Z")
            fillPath("M12,12 A1.5,1.5 0 1,1 11.99,12 Z")
            fillPath("M12,17.5 A1.5,1.5 0 1,1 11.99,17.5 Z")
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            strokePath("M12,15 A3,3 0 1,0 12,9 A3,3 0 1,0 12,15 Z")
            strokePath(
                "M19.4,15 A1.65,1.65 0 0,0 19.73,16.82 L19.79,16.88 A2,2 0 1,1 16.96,19.71 " +
                    "L16.9,19.65 A1.65,1.65 0 0,0 15.08,19.32 A1.65,1.65 0 0,0 14,20.85 V21 " +
                    "A2,2 0 1,1 10,21 V20.91 A1.65,1.65 0 0,0 8.92,19.4 A1.65,1.65 0 0,0 7.1,19.73 " +
                    "L7.04,19.79 A2,2 0 1,1 4.21,16.96 L4.27,16.9 A1.65,1.65 0 0,0 4.6,15.08 " +
                    "A1.65,1.65 0 0,0 3.09,14 H3 A2,2 0 1,1 3,10 H3.09 A1.65,1.65 0 0,0 4.6,8.92 " +
                    "A1.65,1.65 0 0,0 4.27,7.1 L4.21,7.04 A2,2 0 1,1 7.04,4.21 L7.1,4.27 " +
                    "A1.65,1.65 0 0,0 8.92,4.6 H9 A1.65,1.65 0 0,0 10,3.09 V3 A2,2 0 1,1 14,3 " +
                    "V3.09 A1.65,1.65 0 0,0 15.08,4.6 A1.65,1.65 0 0,0 16.9,4.27 L16.96,4.21 " +
                    "A2,2 0 1,1 19.79,7.04 L19.73,7.1 A1.65,1.65 0 0,0 19.4,8.92 V9 " +
                    "A1.65,1.65 0 0,0 20.91,10 H21 A2,2 0 1,1 21,14 H20.91 A1.65,1.65 0 0,0 19.4,15 Z"
            )
        }
    }

    val VerifiedBadge: ImageVector by lazy {
        icon("VerifiedBadge") {
            fillPath("M12,2 A10,10 0 1,0 12.01,2 Z")
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8.5f, 12.3f)
                lineTo(10.8f, 14.6f)
                lineTo(15.6f, 9.6f)
            }
        }
    }

    val ContentCopy: ImageVector by lazy {
        icon("ContentCopy") {
            strokePath("M9,9 H19 V20 H9 Z")
            strokePath("M5,15 H4 A1,1 0 0,1 3,14 V4 A1,1 0 0,1 4,3 H14 A1,1 0 0,1 15,4 V5")
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            strokePath("M6,11 H18 V20 H6 Z")
            strokePath("M8,11 V8 A4,4 0 0,1 16,8 V11")
            fillPath("M12,15.5 A1.2,1.2 0 1,1 11.99,15.5 Z")
        }
    }

    val KeystoreCard: ImageVector by lazy {
        icon("KeystoreCard") {
            strokePath("M3,6 H21 V18 H3 Z")
            strokePath("M3,10 H21")
            strokePath("M7,14 H11")
        }
    }

    val SchoolUser: ImageVector by lazy {
        icon("SchoolUser") {
            strokePath("M2,7 L10,3.5 L18,7 L10,10.5 Z")
            strokePath("M5,8.5 V12.5 C5,14 7.2,15.2 10,15.2 C12.8,15.2 15,14 15,12.5 V8.5")
            strokePath("M18,7.5 V12")
            strokePath("M15.5,16.5 H20.5 V20.5 H15.5 Z")
            strokePath("M16.5,16.5 V15 A1.5,1.5 0 0,1 19.5,15 V16.5")
        }
    }

    val Person: ImageVector by lazy {
        icon("Person") {
            strokePath("M12,11 A3.5,3.5 0 1,0 12,4 A3.5,3.5 0 1,0 12,11 Z")
            strokePath("M5,20 C5,16.5 8.1,14 12,14 C15.9,14 19,16.5 19,20")
        }
    }

    val PersonOff: ImageVector by lazy {
        icon("PersonOff") {
            strokePath("M10,11 A3.5,3.5 0 1,0 10,4 A3.5,3.5 0 1,0 10,11 Z")
            strokePath("M3.5,20 C3.5,16.7 6.3,14.2 10,14.2 C11.7,14.2 13.2,14.7 14.3,15.6")
            strokePath("M16,15 L20,19 M20,15 L16,19")
        }
    }

    val Visibility: ImageVector by lazy {
        icon("Visibility") {
            strokePath("M2,12 C4.5,7.5 8,5.5 12,5.5 C16,5.5 19.5,7.5 22,12 C19.5,16.5 16,18.5 12,18.5 C8,18.5 4.5,16.5 2,12 Z")
            strokePath("M12,14.5 A2.5,2.5 0 1,0 12,9.5 A2.5,2.5 0 1,0 12,14.5 Z")
        }
    }

    val VisibilityOff: ImageVector by lazy {
        icon("VisibilityOff") {
            strokePath("M2,12 C4.5,7.5 8,5.5 12,5.5 C16,5.5 19.5,7.5 22,12 C19.5,16.5 16,18.5 12,18.5 C8,18.5 4.5,16.5 2,12 Z")
            strokePath("M4,4 L20,20")
        }
    }

    val LoginArrow: ImageVector by lazy {
        icon("LoginArrow") {
            strokePath("M13,4 H18 A2,2 0 0,1 20,6 V18 A2,2 0 0,1 18,20 H13")
            strokePath("M4,12 H15 M11.5,8.5 L15,12 L11.5,15.5")
        }
    }

    val LogoutArrow: ImageVector by lazy {
        icon("LogoutArrow") {
            strokePath("M11,4 H6 A2,2 0 0,0 4,6 V18 A2,2 0 0,0 6,20 H11")
            strokePath("M9,12 H20 M16.5,8.5 L20,12 L16.5,15.5")
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            strokePath("M20,12 A8,8 0 1,1 17.6,6.3")
            strokePath("M20,4 V9 H15")
        }
    }

    val Cloud: ImageVector by lazy {
        icon("Cloud") {
            strokePath("M6.5,18 H17.5 A4,4 0 0,0 18.1,10.1 A5.5,5.5 0 0,0 7.4,8.6 A4.2,4.2 0 0,0 6.5,18 Z")
        }
    }

    val BookOpen: ImageVector by lazy {
        icon("BookOpen") {
            strokePath("M12,6.5 C9.8,5.3 6.5,5 3.5,5.8 V18.5 C6.5,17.7 9.8,18 12,19.2 C14.2,18 17.5,17.7 20.5,18.5 V5.8 C17.5,5 14.2,5.3 12,6.5 Z")
            strokePath("M12,6.5 V19.2")
        }
    }

    val BooksShelf: ImageVector by lazy {
        icon("BooksShelf") {
            strokePath("M4,5 H8 V19 H4 Z")
            strokePath("M8,7 H12 V19 H8 Z")
            strokePath("M13,5.5 L17,4.8 L19.8,18.4 L15.8,19.2 Z")
            strokePath("M4,15 H8 M8,15 H12")
        }
    }

    val Fingerprint: ImageVector by lazy {
        icon("Fingerprint") {
            strokePath("M12,11 V14.5 C12,16.5 11.3,18.3 10,19.8")
            strokePath("M15.2,13 C15.2,16.2 14.2,18.7 12.6,20.5")
            strokePath("M8.8,12 C8.8,9.8 10.2,8.4 12,8.4 C13.8,8.4 15.2,9.8 15.2,12")
            strokePath("M5.8,13.5 C5.4,8.9 8.1,5.4 12,5.4 C15.9,5.4 18.6,8.9 18.2,14 C18,16.2 17.3,18.2 16.2,19.7")
            strokePath("M7.5,17.2 C8.2,15.8 8.7,14 8.8,12")
            strokePath("M5.2,5.8 C7.1,4 9.5,3 12,3 C14.5,3 16.9,4 18.8,5.8")
        }
    }

    val Notifications: ImageVector by lazy {
        icon("Notifications") {
            strokePath("M18,8 A6,6 0 0,0 6,8 C6,15 3,17 3,17 H21 C21,17 18,15 18,8 Z")
            strokePath("M13.7,20 A2,2 0 0,1 10.3,20")
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp") {
            strokePath("M11,5 L6,9 H2 V15 H6 L11,19 V5 Z")
            strokePath("M15.5,8.5 A5,5 0 0,1 15.5,15.5")
            strokePath("M18.5,5.5 A9,9 0 0,1 18.5,18.5")
        }
    }

    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            strokePath("M12,19 V5 M6,11 L12,5 L18,11")
        }
    }

    private fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private fun ImageVector.Builder.strokePath(pathData: String, strokeWidth: Float = 1.8f) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            parseSimplePath(pathData)
        }
    }

    private fun ImageVector.Builder.fillPath(pathData: String) {
        path(fill = SolidColor(Color.Black)) {
            parseSimplePath(pathData)
        }
    }

    private fun androidx.compose.ui.graphics.vector.PathBuilder.parseSimplePath(data: String) {
        val tokens = Regex("[A-Za-z]|-?\\d+(?:\\.\\d+)?").findAll(data).map { it.value }.toList()
        var idx = 0
        var cmd = ' '
        while (idx < tokens.size) {
            val token = tokens[idx]
            if (token.length == 1 && token[0].isLetter()) {
                cmd = token[0]
                idx++
                if (cmd == 'Z' || cmd == 'z') {
                    close()
                    continue
                }
            }
            when (cmd) {
                'M' -> {
                    moveTo(tokens[idx].toFloat(), tokens[idx + 1].toFloat())
                    idx += 2
                    cmd = 'L'
                }
                'L' -> {
                    lineTo(tokens[idx].toFloat(), tokens[idx + 1].toFloat())
                    idx += 2
                }
                'H' -> {
                    horizontalLineTo(tokens[idx].toFloat())
                    idx += 1
                }
                'V' -> {
                    verticalLineTo(tokens[idx].toFloat())
                    idx += 1
                }
                'C' -> {
                    curveTo(
                        tokens[idx].toFloat(), tokens[idx + 1].toFloat(),
                        tokens[idx + 2].toFloat(), tokens[idx + 3].toFloat(),
                        tokens[idx + 4].toFloat(), tokens[idx + 5].toFloat()
                    )
                    idx += 6
                }
                'A' -> {
                    arcTo(
                        horizontalEllipseRadius = tokens[idx].toFloat(),
                        verticalEllipseRadius = tokens[idx + 1].toFloat(),
                        theta = tokens[idx + 2].toFloat(),
                        isMoreThanHalf = tokens[idx + 3].toFloat() != 0f,
                        isPositiveArc = tokens[idx + 4].toFloat() != 0f,
                        x1 = tokens[idx + 5].toFloat(),
                        y1 = tokens[idx + 6].toFloat()
                    )
                    idx += 7
                }
                else -> idx++
            }
        }
    }
}

/**
 * Clean vector crest badge inspired by UCSC's maroon & gold seal.
 */
@Composable
fun UcscCrestEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(34.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        val gold = Color(0xFFF2C14E)
        val deepMaroon = Color(0xFF5D0F1C)

        drawCircle(color = gold, radius = radius, center = center)
        drawCircle(color = deepMaroon, radius = radius * 0.84f, center = center)
        drawCircle(
            color = gold,
            radius = radius * 0.72f,
            center = center,
            style = Stroke(width = radius * 0.08f)
        )

        val shield = Path().apply {
            moveTo(center.x - radius * 0.34f, center.y - radius * 0.30f)
            lineTo(center.x + radius * 0.34f, center.y - radius * 0.30f)
            lineTo(center.x + radius * 0.30f, center.y + radius * 0.14f)
            lineTo(center.x, center.y + radius * 0.42f)
            lineTo(center.x - radius * 0.30f, center.y + radius * 0.14f)
            close()
        }
        drawPath(path = shield, color = gold)
        drawRect(
            color = deepMaroon,
            topLeft = Offset(center.x - radius * 0.18f, center.y - radius * 0.14f),
            size = Size(radius * 0.36f, radius * 0.22f)
        )
    }
}
