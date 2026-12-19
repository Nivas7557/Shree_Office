package shree.office.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Pure Kotlin ISO/IEC 18004 Byte-Mode QR Code generator (Versions 1..4, Error Correction Level L)
// Zero external dependencies; encodes local Wi-Fi HTTP URLs (up to 78 UTF-8 bytes) scannable by any phone camera.
object QrCodeEncoder {

    private data class QrVersion(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val eccCodewords: Int,
        val alignCenters: IntArray
    )

    private val VERSIONS = listOf(
        QrVersion(1, 21, 19, 7, intArrayOf()),
        QrVersion(2, 25, 34, 10, intArrayOf(6, 18)),
        QrVersion(3, 29, 55, 15, intArrayOf(6, 22)),
        QrVersion(4, 33, 80, 20, intArrayOf(6, 26))
    )

    // Precomputed GF(256) exp/log tables with primitive polynomial 0x11D
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    // Encodes a UTF-8 string into a square Boolean matrix (true = dark module)
    fun encode(text: String): Array<BooleanArray> {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val ver = VERSIONS.firstOrNull { bytes.size + 2 <= it.dataCodewords } ?: VERSIONS.last()
        val payload = bytes.take(ver.dataCodewords - 2)

        // Build Byte-mode bit stream: mode(0100) + length(8 bits) + data + terminator + pad bytes
        val bits = ArrayList<Int>(ver.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value shr i) and 1)
        }
        appendBits(0b0100, 4) // Byte mode
        appendBits(payload.size, 8)
        for (b in payload) appendBits(b.toInt() and 0xFF, 8)
        val maxBits = ver.dataCodewords * 8
        appendBits(0, minOf(4, maxBits - bits.size))
        while (bits.size % 8 != 0) bits.add(0)

        val dataCw = IntArray(ver.dataCodewords)
        var cwIdx = 0
        var i = 0
        while (i < bits.size && cwIdx < dataCw.size) {
            var v = 0
            for (k in 0 until 8) v = (v shl 1) or bits[i + k]
            dataCw[cwIdx++] = v
            i += 8
        }
        val pads = intArrayOf(0xEC, 0x11)
        var p = 0
        while (cwIdx < dataCw.size) {
            dataCw[cwIdx++] = pads[p % 2]
            p++
        }

        val eccCw = computeReedSolomonEcc(dataCw, ver.eccCodewords)
        val allCodewords = dataCw + eccCw

        val n = ver.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunc = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                isFunc[r][c] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(top: Int, left: Int) {
            for (r in -1..7) {
                for (c in -1..7) {
                    val inside = r in 0..6 && c in 0..6
                    val dark = inside && (r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4))
                    setFunc(top + r, left + c, dark)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (k in 8 until n - 8) {
            setFunc(6, k, k % 2 == 0)
            setFunc(k, 6, k % 2 == 0)
        }

        // Alignment pattern (Versions 2..4)
        if (ver.alignCenters.isNotEmpty()) {
            for (ar in ver.alignCenters) {
                for (ac in ver.alignCenters) {
                    if (isFunc[ar][ac]) continue
                    for (dr in -2..2) {
                        for (dc in -2..2) {
                            val d = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                            setFunc(ar + dr, ac + dc, d != 1)
                        }
                    }
                }
            }
        }

        // Dark module
        setFunc(4 * ver.version + 9, 8, true)

        // Reserve format info areas
        for (k in 0..8) {
            if (!isFunc[8][k]) isFunc[8][k] = true
            if (!isFunc[k][8]) isFunc[k][8] = true
        }
        for (k in 0..7) {
            if (!isFunc[8][n - 1 - k]) isFunc[8][n - 1 - k] = true
            if (!isFunc[n - 1 - k][8]) isFunc[n - 1 - k][8] = true
        }

        // Place data + ECC bits in standard zig-zag column pairs
        var bitPtr = 0
        val totalBits = allCodewords.size * 8
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            val rowRange = if (upward) (n - 1 downTo 0) else (0 until n)
            for (r in rowRange) {
                for (offset in 0..1) {
                    val cc = col - offset
                    if (!isFunc[r][cc]) {
                        val bit = if (bitPtr < totalBits) {
                            ((allCodewords[bitPtr / 8] shr (7 - (bitPtr % 8))) and 1) == 1
                        } else false
                        modules[r][cc] = bit
                        bitPtr++
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Evaluate mask 0..7 and pick lowest penalty score (Mask 0: (r+c)%2==0)
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestGrid = modules

        for (mask in 0..7) {
            val candidate = Array(n) { r -> modules[r].copyOf() }
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (!isFunc[r][c] && maskBit(mask, r, c)) {
                        candidate[r][c] = !candidate[r][c]
                    }
                }
            }
            writeFormatBits(candidate, mask, n)
            val penalty = scorePenalty(candidate, n)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestGrid = candidate
            }
        }
        writeFormatBits(bestGrid, bestMask, n)
        return bestGrid
    }

    private fun maskBit(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> ((r / 2) + (c / 3)) % 2 == 0
        5 -> ((r * c) % 2) + ((r * c) % 3) == 0
        6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
        else -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
    }

    // Format info for ECC Level L (01) + 3-bit mask, BCH(15,5) protected and XORed with 0x5412
    private fun writeFormatBits(grid: Array<BooleanArray>, mask: Int, n: Int) {
        val data = (0b01 shl 3) or mask
        var rem = data shl 10
        val gen = 0x537
        for (i in 14 downTo 10) {
            if ((rem and (1 shl i)) != 0) rem = rem xor (gen shl (i - 10))
        }
        val bits = ((data shl 10) or rem) xor 0x5412
        for (i in 0..5) grid[8][i] = ((bits shr (14 - i)) and 1) == 1
        grid[8][7] = ((bits shr 8) and 1) == 1
        grid[8][8] = ((bits shr 7) and 1) == 1
        grid[7][8] = ((bits shr 6) and 1) == 1
        for (i in 0..5) grid[5 - i][8] = ((bits shr (5 - i)) and 1) == 1

        for (i in 0..7) grid[8][n - 1 - i] = ((bits shr i) and 1) == 1
        for (i in 0..6) grid[n - 1 - i][8] = ((bits shr (14 - i)) and 1) == 1
    }

    private fun scorePenalty(grid: Array<BooleanArray>, n: Int): Int {
        var score = 0
        // Horizontal and vertical runs >= 5
        for (r in 0 until n) {
            var run = 1
            for (c in 1 until n) {
                if (grid[r][c] == grid[r][c - 1]) {
                    run++
                } else {
                    if (run >= 5) score += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) score += 3 + (run - 5)
        }
        for (c in 0 until n) {
            var run = 1
            for (r in 1 until n) {
                if (grid[r][c] == grid[r - 1][c]) {
                    run++
                } else {
                    if (run >= 5) score += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) score += 3 + (run - 5)
        }
        // 2x2 solid blocks
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val b = grid[r][c]
                if (b == grid[r][c + 1] && b == grid[r + 1][c] && b == grid[r + 1][c + 1]) score += 3
            }
        }
        return score
    }

    private fun computeReedSolomonEcc(data: IntArray, eccLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until eccLen) {
            val next = IntArray(gen.size + 1)
            val root = gfExp[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val rem = IntArray(eccLen)
        for (byte in data) {
            val factor = byte xor rem[0]
            System.arraycopy(rem, 1, rem, 0, eccLen - 1)
            rem[eccLen - 1] = 0
            for (i in 0 until eccLen) {
                rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
            }
        }
        return rem
    }
}

// Jetpack Compose Canvas renderer for a crisp scannable ISO-18004 QR Code with 2-module quiet zone
@Composable
fun QrCodeCanvas(
    payload: String,
    size: Dp = 188.dp,
    modifier: Modifier = Modifier
) {
    val matrix = remember(payload) { QrCodeEncoder.encode(payload) }
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(10.dp)
    ) {
        val count = matrix.size
        val cellW = this.size.width / count
        val cellH = this.size.height / count
        for (r in 0 until count) {
            for (c in 0 until count) {
                if (matrix[r][c]) {
                    drawRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}
