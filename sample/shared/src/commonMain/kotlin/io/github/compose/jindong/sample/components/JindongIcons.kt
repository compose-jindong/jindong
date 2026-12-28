/*
 * Copyright (C) 2026 compose-jindong
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.compose.jindong.sample.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Self-defined [ImageVector]s for the harness, replacing emoji/text glyphs that render as inconsistent
 * color emoji on iOS. All icons live on a 24x24 viewport; filled icons (Play) tint via the [Icon]
 * `tint`, stroked icons (chevrons, close, theme) use a 2px stroke also driven by `tint`.
 *
 * Built lazily and memoized so the path is allocated once per call site.
 */
object JindongIcons {

  /** Solid right-pointing play triangle. */
  val Play: ImageVector
    get() = cache("play") {
      filled {
        moveTo(8f, 5f)
        lineTo(19f, 12f)
        lineTo(8f, 19f)
        close()
      }
    }

  /** Left chevron (back). */
  val ChevronLeft: ImageVector
    get() = cache("chevron-left") {
      stroked {
        moveTo(15f, 5f)
        lineTo(8f, 12f)
        lineTo(15f, 19f)
      }
    }

  /** Close / delete (X). */
  val Close: ImageVector
    get() = cache("close") {
      stroked {
        moveTo(6f, 6f)
        lineTo(18f, 18f)
        moveTo(18f, 6f)
        lineTo(6f, 18f)
      }
    }

  /** Stop square. */
  val Stop: ImageVector
    get() = cache("stop") {
      filled {
        moveTo(6.5f, 6.5f)
        lineTo(17.5f, 6.5f)
        lineTo(17.5f, 17.5f)
        lineTo(6.5f, 17.5f)
        close()
      }
    }

  /** Two sheets (copy). */
  val Copy: ImageVector
    get() = cache("copy") {
      stroked {
        moveTo(9f, 9f)
        lineTo(20f, 9f)
        lineTo(20f, 20f)
        lineTo(9f, 20f)
        close()
        moveTo(5f, 15f)
        lineTo(4f, 15f)
        lineTo(4f, 4f)
        lineTo(15f, 4f)
        lineTo(15f, 5f)
      }
    }

  /** Check mark (copied). */
  val Check: ImageVector
    get() = cache("check") {
      stroked {
        moveTo(5f, 12.5f)
        lineTo(10f, 17.5f)
        lineTo(19f, 7f)
      }
    }

  /** One wave (patterns). */
  val Wave: ImageVector
    get() = cache("wave") {
      stroked {
        moveTo(2.5f, 15f)
        curveTo(6.5f, 15f, 6f, 6f, 10f, 6f)
        curveTo(14f, 6f, 13f, 18f, 16.5f, 18f)
        curveTo(19f, 18f, 19f, 13f, 21.5f, 13f)
      }
    }

  /** A fingertip with rings around it (live). */
  val Touch: ImageVector
    get() = cache("touch") {
      stroked {
        moveTo(12f, 9.5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
        close()
        moveTo(12f, 3.5f)
        arcToRelative(8.5f, 8.5f, 0f, true, true, 0f, 17f)
        arcToRelative(8.5f, 8.5f, 0f, true, true, 0f, -17f)
        close()
      }
    }

  /** A phone. */
  val Phone: ImageVector
    get() = cache("phone") {
      stroked {
        moveTo(9f, 3f)
        lineTo(15f, 3f)
        arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
        lineTo(17f, 19f)
        arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
        lineTo(9f, 21f)
        arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
        lineTo(7f, 5f)
        arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
        close()
      }
    }
}

private val iconCache = HashMap<String, ImageVector>()

private fun cache(name: String, build: ImageVector.Builder.() -> Unit): ImageVector = iconCache.getOrPut(name) {
  ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply(build).build()
}

/** Adds a filled path tinted by the [Icon] color (fillAlpha 1). */
private fun ImageVector.Builder.filled(pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
  path(
    fill = SolidColor(Color.Black),
    stroke = null,
    pathBuilder = pathBuilder,
  )
}

/** Adds a 2px stroked path tinted by the [Icon] color (no fill). */
private fun ImageVector.Builder.stroked(pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
  path(
    fill = null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
    pathBuilder = pathBuilder,
  )
}
