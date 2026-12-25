package com.tangtingtung.readmate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.util.zip.Inflater

/**
 * Assertions for the adaptive-icon layers installed from `assets-src/readmate-icon-baru-2.png`
 * (bookshelf art, navy square background, no white corners).
 *
 * **Validates: Requirements 30.2, 30.3, 30.4, 30.5, 30.6, 30.8**
 *
 * Uses a self-contained Kotlin PNG decoder (chunks + zlib inflate + scanline
 * unfiltering) because `javax.imageio` / `java.awt` are unavailable on the
 * Android unit-test classpath.
 *
 * Assertions per density (mdpi 108px, hdpi 162px, xhdpi 216px, xxhdpi 324px,
 * xxxhdpi 432px):
 *
 * ic_launcher_foreground.png
 *   (a) Canvas width and height equal the expected pixel size for the density.
 *   (b) No near-white pixel (R>240 AND G>240 AND B>240) outside the 33dp Safe Zone
 *       (white book spines allowed inside).
 *   (c) Every pixel with alpha>0 and Euclidean RGB distance > 60 from art-navy (18,36,92)
 *       lies within 33dp of center.
 *
 * ic_launcher_monochrome.png
 *   (d1) Every opaque pixel (alpha > 0) has RGB #FFFFFF (white).
 *   (d2) All opaque pixels lie within 33dp of the canvas center.
 *
 * ic_launcher.png (legacy)
 *   (e) Legacy ic_launcher.png corners are transparent or navy (rounded-rectangle mask);
 *       edge midpoints are navy-ish; no near-white in corners.
 */
class LauncherIconSafeZoneTest {

    private data class Density(val name: String, val px: Int)

    private val densities = listOf(
        Density("mdpi", 108),
        Density("hdpi", 162),
        Density("xhdpi", 216),
        Density("xxhdpi", 324),
        Density("xxxhdpi", 432),
    )

    // Art navy reference: gradient around #12245C
    private val artNavyR = 18
    private val artNavyG = 36
    private val artNavyB = 92

    /** Returns true if the pixel's RGB is within Euclidean distance 60 of the art navy (18,36,92). */
    private fun isArtNavy(r: Int, g: Int, b: Int): Boolean {
        val dr = r - artNavyR
        val dg = g - artNavyG
        val db = b - artNavyB
        return Math.sqrt((dr * dr + dg * dg + db * db).toDouble()) <= 60.0
    }

    // ------------------------------------------------------------------
    // Minimal PNG decoder (pure Kotlin: java.io.File + java.util.zip.Inflater)
    // ------------------------------------------------------------------

    /** A decoded PNG as straight (non-premultiplied) ARGB pixels. */
    private class RgbaImage(val width: Int, val height: Int, val argb: IntArray) {
        fun argbAt(x: Int, y: Int): Int = argb[y * width + x]
    }

    private fun readUInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun paeth(a: Int, b: Int, c: Int): Int {
        val p = a + b - c
        val pa = Math.abs(p - a)
        val pb = Math.abs(p - b)
        val pc = Math.abs(p - c)
        return when {
            pa <= pb && pa <= pc -> a
            pb <= pc -> b
            else -> c
        }
    }

    private fun inflateAll(zlibStream: ByteArray, expectedSize: Int): ByteArray {
        val inflater = Inflater()
        inflater.setInput(zlibStream)
        val out = ByteArray(expectedSize)
        var written = 0
        try {
            while (!inflater.finished() && written < expectedSize) {
                val n = inflater.inflate(out, written, expectedSize - written)
                written += n
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            }
        } finally {
            inflater.end()
        }
        assertTrue(written == expectedSize, "zlib stream produced $written of $expectedSize bytes")
        return out
    }

    /**
     * Decodes a non-interlaced PNG to ARGB pixels. Supports 8-bit truecolor
     * RGBA/RGB, grayscale and gray+alpha, and palette images of any bit depth
     * (with optional tRNS transparency), which covers every format the icon
     * tool may emit.
     */
    private fun decodePng(file: File): RgbaImage {
        val b = file.readBytes()
        val signature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
        for (i in signature.indices) {
            assertTrue(b[i] == signature[i], "${file.name}: not a PNG (bad signature)")
        }

        var width = -1
        var height = -1
        var bitDepth = -1
        var colorType = -1
        var palette: IntArray? = null   // packed 0xRRGGBB per palette index
        var trns: IntArray? = null      // alpha per palette index
        val idatChunks = ArrayList<ByteArray>()

        var pos = 8
        while (pos + 8 <= b.size) {
            val length = readUInt(b, pos)
            val type = String(b, pos + 4, 4, Charsets.US_ASCII)
            val dataStart = pos + 8
            when (type) {
                "IHDR" -> {
                    width = readUInt(b, dataStart)
                    height = readUInt(b, dataStart + 4)
                    bitDepth = b[dataStart + 8].toInt() and 0xFF
                    colorType = b[dataStart + 9].toInt() and 0xFF
                    assertEquals(0, b[dataStart + 10].toInt(), "${file.name}: unsupported compression method")
                    assertEquals(0, b[dataStart + 11].toInt(), "${file.name}: unsupported filter method")
                    assertEquals(0, b[dataStart + 12].toInt(), "${file.name}: interlaced PNGs are not supported")
                }
                "PLTE" -> {
                    val count = length / 3
                    palette = IntArray(count) { i ->
                        ((b[dataStart + 3 * i].toInt() and 0xFF) shl 16) or
                            ((b[dataStart + 3 * i + 1].toInt() and 0xFF) shl 8) or
                            (b[dataStart + 3 * i + 2].toInt() and 0xFF)
                    }
                }
                "tRNS" -> {
                    trns = IntArray(length) { i -> b[dataStart + i].toInt() and 0xFF }
                }
                "IDAT" -> idatChunks += b.copyOfRange(dataStart, dataStart + length)
                "IEND" -> {
                    pos = b.size
                    continue
                }
            }
            pos = dataStart + length + 4 // skip CRC
        }

        assertTrue(width > 0 && height > 0, "${file.name}: missing IHDR")
        val channels = when (colorType) {
            0 -> 1 // grayscale
            2 -> 3 // truecolor RGB
            3 -> 1 // palette index
            4 -> 2 // grayscale + alpha
            6 -> 4 // truecolor RGBA
            else -> throw AssertionError("${file.name}: unsupported color type $colorType")
        }
        if (colorType == 3) {
            assertTrue(
                bitDepth == 1 || bitDepth == 2 || bitDepth == 4 || bitDepth == 8,
                "${file.name}: unsupported palette bit depth $bitDepth",
            )
        } else {
            assertEquals(8, bitDepth, "${file.name}: unsupported bit depth $bitDepth for color type $colorType")
        }
        if (colorType == 3) {
            assertTrue(palette != null, "${file.name}: palette image without PLTE chunk")
        }

        val zlibStream = ByteArray(idatChunks.sumOf { it.size })
        var offset = 0
        for (chunk in idatChunks) {
            chunk.copyInto(zlibStream, offset)
            offset += chunk.size
        }
        assertTrue(zlibStream.isNotEmpty(), "${file.name}: no IDAT chunks")

        val bpp = if (bitDepth == 8) channels else 1
        val rowBytes = if (bitDepth == 8) width * channels else (width * bitDepth + 7) / 8
        val stride = 1 + rowBytes
        val rawBytes = inflateAll(zlibStream, stride * height)
        val raw = IntArray(rawBytes.size)
        for (i in rawBytes.indices) raw[i] = rawBytes[i].toInt() and 0xFF

        // Undo per-scanline filters 0..4 (None, Sub, Up, Average, Paeth),
        // keeping every byte as an unsigned int in `raw`.
        var previous = IntArray(rowBytes)
        var current = IntArray(rowBytes)
        for (y in 0 until height) {
            val rowStart = y * stride
            val filter = raw[rowStart]
            for (i in 0 until rowBytes) {
                val value = raw[rowStart + 1 + i]
                val left = if (i >= bpp) current[i - bpp] else 0
                val up = previous[i]
                val upLeft = if (i >= bpp) previous[i - bpp] else 0
                current[i] = when (filter) {
                    0 -> value
                    1 -> value + left
                    2 -> value + up
                    3 -> value + ((left + up) / 2)
                    4 -> value + paeth(left, up, upLeft)
                    else -> throw AssertionError("${file.name}: unknown filter type $filter")
                } and 0xFF
            }
            for (i in 0 until rowBytes) raw[rowStart + 1 + i] = current[i]
            val swapped = previous
            previous = current
            current = swapped
        }
        fun rowByte(y: Int, i: Int): Int = raw[y * stride + 1 + i]

        val argb = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r: Int
                val g: Int
                val bl: Int
                val a: Int
                when (colorType) {
                    6 -> {
                        val p = x * 4
                        r = rowByte(y, p)
                        g = rowByte(y, p + 1)
                        bl = rowByte(y, p + 2)
                        a = rowByte(y, p + 3)
                    }
                    2 -> {
                        val p = x * 3
                        r = rowByte(y, p)
                        g = rowByte(y, p + 1)
                        bl = rowByte(y, p + 2)
                        a = 255
                    }
                    4 -> {
                        val p = x * 2
                        r = rowByte(y, p)
                        g = r
                        bl = r
                        a = rowByte(y, p + 1)
                    }
                    0 -> {
                        r = rowByte(y, x)
                        g = r
                        bl = r
                        a = 255
                    }
                    else -> { // palette (colorType == 3)
                        val index = when (bitDepth) {
                            8 -> rowByte(y, x)
                            4 -> (rowByte(y, x / 2) shr (if (x % 2 == 0) 4 else 0)) and 0x0F
                            2 -> (rowByte(y, x / 4) shr (3 - (x % 4) * 2)) and 0x03
                            else -> (rowByte(y, x / 8) shr (7 - (x % 8))) and 0x01
                        }
                        val rgb = palette!![index]
                        r = (rgb shr 16) and 0xFF
                        g = (rgb shr 8) and 0xFF
                        bl = rgb and 0xFF
                        a = trns?.getOrNull(index) ?: 255
                    }
                }
                argb[y * width + x] = (a shl 24) or (r shl 16) or (g shl 8) or bl
            }
        }
        return RgbaImage(width, height, argb)
    }

    // ------------------------------------------------------------------
    // Icon assertions
    // ------------------------------------------------------------------

    private fun resFile(density: Density, layer: String): File {
        val file = File("src/main/res/mipmap-${density.name}/ic_launcher_$layer.png")
        assertTrue(file.exists(), "missing ${file.absolutePath}")
        return file
    }

    private fun legacyResFile(density: Density): File {
        val file = File("src/main/res/mipmap-${density.name}/ic_launcher.png")
        assertTrue(file.exists(), "missing ${file.absolutePath}")
        return file
    }

    /** Safe-Zone radius in pixels: 33dp of the 108dp canvas, plus a 1px tolerance. */
    private fun safeRadiusPx(sizePx: Int): Double = sizePx * 33.0 / 108.0 + 1.0

    private fun assertCanvasSize(image: RgbaImage, density: Density, layer: String) {
        assertEquals(
            density.px,
            image.width,
            "$layer/${density.name}: canvas width must be ${density.px}px (108dp)",
        )
        assertEquals(
            density.px,
            image.height,
            "$layer/${density.name}: canvas height must be ${density.px}px (108dp)",
        )
    }

    /**
     * Assertion (b): no near-white pixel (R>240 AND G>240 AND B>240) may appear
     * outside the 33dp Safe Zone. White book spines inside the safe zone are allowed.
     */
    private fun assertNoNearWhiteOutsideSafeZone(image: RgbaImage, density: Density, layer: String) {
        val limit = safeRadiusPx(image.width)
        val cx = image.width / 2.0
        val cy = image.height / 2.0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val argb = image.argbAt(x, y)
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF
                if (!(r > 240 && g > 240 && b > 240)) continue   // not near-white, skip
                val dx = x + 0.5 - cx
                val dy = y + 0.5 - cy
                val dist = Math.sqrt(dx * dx + dy * dy)
                assertTrue(
                    dist <= limit,
                    "$layer/${density.name}: near-white pixel ($x,$y) RGB #%02X%02X%02X ".format(r, g, b) +
                        "at distance $dist is outside safe-zone radius $limit",
                )
            }
        }
    }

    /**
     * Assertion (c): every visible pixel (alpha > 0) that is NOT art-navy
     * (Euclidean distance > 60 from (18,36,92)) must lie within the 33dp Safe Zone.
     */
    private fun assertNonNavySubjectInSafeZone(image: RgbaImage, density: Density) {
        val limit = safeRadiusPx(image.width)
        val cx = image.width / 2.0
        val cy = image.height / 2.0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val argb = image.argbAt(x, y)
                if (argb ushr 24 == 0) continue   // fully transparent
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF
                if (isArtNavy(r, g, b)) continue  // navy background, exempt
                val dx = x + 0.5 - cx
                val dy = y + 0.5 - cy
                val dist = Math.sqrt(dx * dx + dy * dy)
                assertTrue(
                    dist <= limit,
                    "foreground/${density.name}: non-navy pixel ($x,$y) RGB #%02X%02X%02X ".format(r, g, b) +
                        "at distance $dist exceeds safe-zone radius $limit",
                )
            }
        }
    }

    /**
     * Assertion (d1) + (d2): every opaque pixel in the monochrome layer is white #FFFFFF
     * and lies within the 33dp Safe Zone.
     */
    private fun assertMonochromeSingleRgb(image: RgbaImage, density: Density) {
        val limit = safeRadiusPx(image.width)
        val cx = image.width / 2.0
        val cy = image.height / 2.0
        var visiblePixels = 0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val argb = image.argbAt(x, y)
                if (argb ushr 24 == 0) continue
                visiblePixels++
                // (d1) white RGB
                assertEquals(
                    0xFFFFFF,
                    argb and 0xFFFFFF,
                    "monochrome/${density.name}: visible pixel ($x,$y) has RGB ${"%06X".format(argb and 0xFFFFFF)} " +
                        "but every pixel with alpha > 0 must be white #FFFFFF",
                )
                // (d2) within safe zone
                val dx = x + 0.5 - cx
                val dy = y + 0.5 - cy
                val dist = Math.sqrt(dx * dx + dy * dy)
                assertTrue(
                    dist <= limit,
                    "monochrome/${density.name}: visible pixel ($x,$y) at distance $dist exceeds safe-zone radius $limit",
                )
            }
        }
        assertTrue(
            visiblePixels > 0,
            "monochrome/${density.name}: layer has no pixels with alpha > 0; a visible silhouette is required",
        )
    }

    /**
     * Assertion (e): the legacy ic_launcher.png has a rounded-rectangle mask.
     *   - 4×4 corner blocks must be transparent (alpha=0) or navy-ish; must NOT be near-white.
     *   - The pixel at the midpoint of each edge must be navy-ish (distance ≤ 60 from art navy).
     */
    private fun assertLegacyCornersTransparentOrNavy(image: RgbaImage, density: Density) {
        val w = image.width
        val h = image.height
        val corners = listOf(
            Triple("top-left",     0,     0),
            Triple("top-right",    w - 4, 0),
            Triple("bottom-left",  0,     h - 4),
            Triple("bottom-right", w - 4, h - 4),
        )
        for ((cornerName, ox, oy) in corners) {
            for (dy in 0 until 4) {
                for (dx in 0 until 4) {
                    val argb = image.argbAt(ox + dx, oy + dy)
                    val a = argb ushr 24
                    val r = (argb shr 16) and 0xFF
                    val g = (argb shr 8) and 0xFF
                    val b = argb and 0xFF
                    // must not be near-white
                    assertTrue(
                        !(r > 240 && g > 240 && b > 240),
                        "legacy/${density.name}: $cornerName corner pixel (${ox+dx},${oy+dy}) " +
                            "has near-white RGB #%02X%02X%02X".format(r, g, b),
                    )
                    // must be transparent or navy
                    assertTrue(
                        a == 0 || isArtNavy(r, g, b),
                        "legacy/${density.name}: $cornerName corner pixel (${ox+dx},${oy+dy}) " +
                            "has alpha=$a RGB #%02X%02X%02X; must be transparent or navy".format(r, g, b),
                    )
                }
            }
        }
        // Edge midpoints must be navy (the flat sides of the rounded rect are fully opaque navy)
        val midpoints = listOf(
            Triple("top-mid",    w / 2, 0),
            Triple("bottom-mid", w / 2, h - 1),
            Triple("left-mid",   0,     h / 2),
            Triple("right-mid",  w - 1, h / 2),
        )
        for ((midName, mx, my) in midpoints) {
            val argb = image.argbAt(mx, my)
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            assertTrue(
                isArtNavy(r, g, b),
                "legacy/${density.name}: $midName pixel ($mx,$my) RGB #%02X%02X%02X " +
                    "is not navy-ish (must be within distance 60 of #12245C)".format(r, g, b),
            )
        }
    }

    // ------------------------------------------------------------------
    // Test methods
    // ------------------------------------------------------------------

    /**
     * (a) Canvas size equals expected density pixels.
     * (b) No near-white pixels outside the 33dp Safe Zone (white book spines inside are allowed).
     */
    @Test
    fun `foreground layers have correct canvas size and no near-white pixels outside safe zone`() {
        for (density in densities) {
            val image = decodePng(resFile(density, "foreground"))
            assertCanvasSize(image, density, "foreground")
            assertNoNearWhiteOutsideSafeZone(image, density, "foreground")
        }
    }

    /**
     * (c) Non-navy subject pixels (alpha > 0 and Euclidean distance > 60 from art-navy) lie
     * within the 33dp Safe Zone. Navy background pixels may appear anywhere on the canvas.
     */
    @Test
    fun `foreground non-navy subject pixels lie within safe zone`() {
        for (density in densities) {
            val image = decodePng(resFile(density, "foreground"))
            assertNonNavySubjectInSafeZone(image, density)
        }
    }

    /**
     * (d1) Every opaque monochrome pixel is white #FFFFFF.
     * (d2) Every opaque monochrome pixel lies within 33dp of center.
     * (e)  Legacy ic_launcher.png 4×4 corner blocks are transparent or navy;
     *      edge midpoints are navy-ish; no near-white in corners.
     */
    @Test
    fun `monochrome layers are white silhouettes inside safe zone and legacy corners are transparent or navy`() {
        for (density in densities) {
            val mono = decodePng(resFile(density, "monochrome"))
            assertCanvasSize(mono, density, "monochrome")
            assertMonochromeSingleRgb(mono, density)

            val legacy = decodePng(legacyResFile(density))
            assertLegacyCornersTransparentOrNavy(legacy, density)
        }
    }
}
