package com.macle.royaleassist.ocr

import com.macle.royaleassist.image.ArgbImage

/**
 * Finds the opponent's name by colour instead of by text: the game draws it in saturated pink or
 * orange, the clan and league in white. That works even when the recognizers return nothing for a
 * short, outlined name ("YE", "aña"), and [warmMask] turns it into black-on-white text that the
 * recognizers read far better than the gradient-and-outline original.
 */
object NameBand {
    /**
     * Tight box (in [img] coordinates) of the name-coloured text inside [search], or null when there
     * are too few warm pixels. The densest run of rows wins (a pink tower or gift elsewhere in the
     * strip is thinner), then the densest cluster of columns inside it.
     */
    fun find(img: ArgbImage, search: Box, minPixels: Int = 20): Box? {
        val l = search.left.coerceIn(0, img.width - 1)
        val t = search.top.coerceIn(0, img.height - 1)
        val r = search.right.coerceIn(l + 1, img.width)
        val b = search.bottom.coerceIn(t + 1, img.height)
        val w = r - l
        val h = b - t
        val rows = IntArray(h)
        var total = 0
        for (y in 0 until h) for (x in 0 until w) {
            if (ColorStats.isWarm(img.getPixel(l + x, t + y))) { rows[y]++; total++ }
        }
        if (total < minPixels) return null
        val rowMax = rows.max()
        val rowThr = maxOf(2, rowMax / 5)
        // Runs of rows at/above the threshold, bridging one-row gaps; keep the one with most pixels.
        var bestStart = -1; var bestEnd = -1; var bestSum = 0
        var y = 0
        while (y < h) {
            if (rows[y] < rowThr) { y++; continue }
            val start = y
            var end = y
            var sum = 0
            var gap = 0
            while (y < h && gap <= 1) {
                if (rows[y] >= rowThr) { end = y; gap = 0; sum += rows[y] } else gap++
                y++
            }
            if (sum > bestSum) { bestSum = sum; bestStart = start; bestEnd = end }
        }
        if (bestStart < 0 || bestEnd - bestStart + 1 < 6) return null
        val runH = bestEnd - bestStart + 1
        val cols = IntArray(w)
        for (yy in bestStart..bestEnd) for (x in 0 until w) {
            if (ColorStats.isWarm(img.getPixel(l + x, t + yy))) cols[x]++
        }
        // Column clusters: neighbouring columns with warm pixels, joined across gaps up to one text height.
        var bs = -1; var be = -1; var bSum = 0
        var x = 0
        while (x < w) {
            if (cols[x] == 0) { x++; continue }
            val s = x
            var e = x
            var sum = 0
            var gap = 0
            while (x < w && gap <= runH) {
                if (cols[x] > 0) { e = x; gap = 0; sum += cols[x] } else gap++
                x++
            }
            if (sum > bSum) { bSum = sum; bs = s; be = e }
        }
        if (bs < 0 || be - bs + 1 < 4) return null
        val pad = 2
        return Box(
            (l + bs - pad).coerceAtLeast(0), (t + bestStart - pad).coerceAtLeast(0),
            (l + be + 1 + pad).coerceAtMost(img.width), (t + bestEnd + 1 + pad).coerceAtMost(img.height),
        )
    }

    /**
     * Glyph boxes (8-connected name-coloured blobs, left to right) inside [box], in [img] coordinates. The
     * dot of an i/j and accents are merged into their letter. Used to read letter sizes for [CaseFix].
     */
    fun components(img: ArgbImage, box: Box, minArea: Int = 6): List<Box> {
        val l = box.left.coerceIn(0, img.width - 1)
        val t = box.top.coerceIn(0, img.height - 1)
        val w = box.right.coerceIn(l + 1, img.width) - l
        val h = box.bottom.coerceIn(t + 1, img.height) - t
        val warm = BooleanArray(w * h) { ColorStats.isWarm(img.getPixel(l + it % w, t + it / w)) }
        val seen = BooleanArray(w * h)
        val blobs = mutableListOf<Box>()
        val stack = IntArray(w * h)
        for (start in warm.indices) {
            if (!warm[start] || seen[start]) continue
            var sp = 0
            stack[sp++] = start; seen[start] = true
            var minX = w; var minY = h; var maxX = 0; var maxY = 0; var area = 0
            while (sp > 0) {
                val i = stack[--sp]
                val x = i % w; val y = i / w
                area++
                if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y; if (y > maxY) maxY = y
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx; val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val ni = ny * w + nx
                    if (warm[ni] && !seen[ni]) { seen[ni] = true; stack[sp++] = ni }
                }
            }
            if (area >= minArea) blobs += Box(l + minX, t + minY, l + maxX + 1, t + maxY + 1)
        }
        // Merge small blobs (i/j dots, accents) into the letter below them.
        val tall = blobs.maxOfOrNull { it.height } ?: return emptyList()
        val merged = blobs.sortedBy { it.left }.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            for (a in merged.toList()) {
                if (a.height >= tall * 0.4) continue
                val b = merged.firstOrNull { o ->
                    o !== a && o.height >= tall * 0.4 && a.bottom <= o.top + 2 &&
                        minOf(a.right, o.right) - maxOf(a.left, o.left) >= minOf(a.width, o.width) / 2
                } ?: continue
                merged.remove(a); merged.remove(b)
                merged += Box(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
                changed = true
                break
            }
        }
        return merged.sortedBy { it.left }
    }

    /** White frame around the mask: recognizers misread text that touches the image edge. */
    const val BORDER = 4

    /**
     * [box] of [img] as black text on white, framed by [BORDER] white pixels: name-coloured pixels
     * black, everything else white. Not thickened: on the phone scans the thickened version filled the
     * counters of O/P/D and read as noise, the plain one read "cHOMpi" and "無課KiNCMI".
     */
    fun warmMask(img: ArgbImage, box: Box): ArgbImage {
        val l = box.left.coerceIn(0, img.width - 1)
        val t = box.top.coerceIn(0, img.height - 1)
        val w = (box.right.coerceIn(l + 1, img.width)) - l
        val h = (box.bottom.coerceIn(t + 1, img.height)) - t
        val ow = w + 2 * BORDER
        val out = IntArray(ow * (h + 2 * BORDER)) { WHITE }
        for (y in 0 until h) for (x in 0 until w) {
            if (ColorStats.isWarm(img.getPixel(l + x, t + y))) out[(y + BORDER) * ow + x + BORDER] = BLACK
        }
        return ArgbImage(ow, h + 2 * BORDER, out)
    }

    private const val WHITE = -1          // 0xFFFFFFFF
    private const val BLACK = 0xFF000000.toInt()
}
