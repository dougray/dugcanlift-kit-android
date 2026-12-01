package com.dugcanlift.liftocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.dugcanlift.kit.PhotoPreparation

/**
 * A picture the Photo Picker handed over, decoded upright into memory. Nothing is written
 * anywhere: the bitmap lives until the reader recycles it.
 *
 * API 28+ decodes with [ImageDecoder], which applies the EXIF orientation itself; API 26-27 use
 * [BitmapFactory] and turn the picture by its [ExifInterface] orientation. Either way it is
 * sampled down so neither side exceeds twice [PhotoPreparation.MAX_LONG_SIDE_PX] before the
 * preparation scales it exactly, which keeps a 48-megapixel camera photo out of memory.
 */
object PhotoDecoding {
    /** Neither side is decoded larger than this. */
    const val MAX_DECODED_SIDE_PX = 2 * PhotoPreparation.MAX_LONG_SIDE_PX

    /** The power-of-two sample size that brings [w] × [h] within [MAX_DECODED_SIDE_PX]. */
    fun sampleSize(w: Int, h: Int): Int {
        var sample = 1
        while (maxOf(w, h) / sample > MAX_DECODED_SIDE_PX) sample *= 2
        return sample
    }

    fun decode(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
            }.let { argb8888(it) }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalArgumentException("not a picture")
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        return argb8888(upright(decoded, orientation))
    }

    /** A bitmap turned (and mirrored) by an EXIF orientation; the same bitmap when it is normal. */
    fun upright(bitmap: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.setRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.setRotate(-90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.setRotate(-90f)
            else -> return bitmap
        }
        val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        if (turned !== bitmap) bitmap.recycle()
        return turned
    }

    private fun argb8888(bitmap: Bitmap): Bitmap {
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        bitmap.recycle()
        return copy
    }
}
