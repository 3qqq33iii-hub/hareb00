package com.example.ui.components

import android.graphics.Bitmap
import coil.size.Size
import coil.transform.Transformation

/**
 * Crops outer transparent margins from frame bitmaps so the visible frame artwork
 * fills 100% of the category card area with zero empty padding outside the frame.
 */
internal fun trimBitmapTransparentMargins(source: Bitmap, alphaThreshold: Int = 8): Bitmap {
  val width = source.width
  val height = source.height
  if (width <= 0 || height <= 0) return source
  if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
    if (source.config == Bitmap.Config.HARDWARE) return source
  }

  val pixels = IntArray(width * height)
  source.getPixels(pixels, 0, width, 0, 0, width, height)

  var minX = width
  var minY = height
  var maxX = -1
  var maxY = -1

  for (y in 0 until height) {
    val rowOffset = y * width
    for (x in 0 until width) {
      val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
      if (alpha > alphaThreshold) {
        if (x < minX) minX = x
        if (x > maxX) maxX = x
        if (y < minY) minY = y
        if (y > maxY) maxY = y
      }
    }
  }

  if (maxX < minX || maxY < minY) return source
  if (minX == 0 && minY == 0 && maxX == width - 1 && maxY == height - 1) return source

  val cropWidth = (maxX - minX + 1).coerceAtLeast(1)
  val cropHeight = (maxY - minY + 1).coerceAtLeast(1)
  return Bitmap.createBitmap(source, minX, minY, cropWidth, cropHeight)
}

internal object TrimFrameMarginsTransformation : Transformation {
  override val cacheKey: String = "trim_frame_margins_v1"

  override suspend fun transform(input: Bitmap, size: Size): Bitmap =
    trimBitmapTransparentMargins(input)
}
