package dev.phoneagent.core.qr

/**
 * 二维码编码（字节模式，版本 1–10，纠错等级 L/M）。
 *
 * 为什么自己写：微信视频号的链接不是深链，只能靠扫一扫识别；而「把链接变成二维码」必须在手机上完成
 * （任务包不联网、不加载运行时代码），所以编码器得是本地纯 Kotlin。I2 只禁“运行时代码”，
 * 这类固定算法属于平台实现，和 OCR 同类。
 *
 * 只做字节模式：链接是 ASCII，够用；不做汉字/数字/字母数字混合模式能省下大量分支。
 * 掩码默认按规范罚分挑选，也可以指定（测试用固定掩码和 Python 的 qrcode 对拍）。
 */
object QrCode {
    enum class Ecc(val ordinal2: Int, val formatBits: Int) {
        L(0, 1),
        M(1, 0),
    }

    /** 画好的方阵：true 表示黑块。 */
    class Matrix(val size: Int, private val cells: BooleanArray) {
        operator fun get(x: Int, y: Int): Boolean = cells[y * size + x]
    }

    fun encode(text: String, ecc: Ecc = Ecc.M, mask: Int? = null): Matrix {
        val data = text.toByteArray(Charsets.UTF_8)
        val version = pickVersion(data.size, ecc)
        val bits = BitBuffer()
        bits.put(0b0100, 4) // 字节模式
        bits.put(data.size, if (version <= 9) 8 else 16)
        data.forEach { bits.put(it.toInt() and 0xFF, 8) }
        val capacityBits = dataCodewords(version, ecc) * 8
        bits.put(0, minOf(4, capacityBits - bits.length))
        while (bits.length % 8 != 0) bits.put(0, 1)
        // 剩下的数据码字按标准交替填 0xEC / 0x11（不填的话纠错码全错，扫不出来）
        val bytes = bits.toBytes().toMutableList()
        var pad = 0xEC
        while (bytes.size < capacityBits / 8) {
            bytes.add(pad.toByte())
            pad = if (pad == 0xEC) 0x11 else 0xEC
        }
        val withEcc = addEcc(bytes.toByteArray(), version, ecc)
        val matrix = buildMatrix(withEcc, version, ecc, mask ?: 0)
        return matrix
    }

    // ---- 版本与容量 ----

    /** 每个版本、每种纠错等级的（数据码字数，纠错码字数/块，块数）。只列 L/M 且版本 1–10。 */
    private val TABLE: Map<Int, Map<Ecc, Triple<Int, Int, Int>>> = mapOf(
        1 to mapOf(Ecc.L to Triple(19, 7, 1), Ecc.M to Triple(16, 10, 1)),
        2 to mapOf(Ecc.L to Triple(34, 10, 1), Ecc.M to Triple(28, 16, 1)),
        3 to mapOf(Ecc.L to Triple(55, 15, 1), Ecc.M to Triple(44, 26, 1)),
        4 to mapOf(Ecc.L to Triple(80, 20, 1), Ecc.M to Triple(64, 18, 2)),
        5 to mapOf(Ecc.L to Triple(108, 26, 1), Ecc.M to Triple(86, 24, 2)),
        6 to mapOf(Ecc.L to Triple(136, 18, 2), Ecc.M to Triple(108, 16, 4)),
        7 to mapOf(Ecc.L to Triple(156, 20, 2), Ecc.M to Triple(124, 18, 4)),
        8 to mapOf(Ecc.L to Triple(194, 24, 2), Ecc.M to Triple(154, 22, 2)),
        9 to mapOf(Ecc.L to Triple(232, 30, 2), Ecc.M to Triple(182, 22, 2)),
        10 to mapOf(Ecc.L to Triple(274, 18, 2), Ecc.M to Triple(216, 26, 4)),
    )

    /** 对齐图形中心坐标（版本 1–10），标准表。 */
    private val ALIGN = listOf(
        listOf(),
        listOf(6, 18),
        listOf(6, 22),
        listOf(6, 26),
        listOf(6, 30),
        listOf(6, 34),
        listOf(6, 22, 38),
        listOf(6, 24, 42),
        listOf(6, 26, 46),
        listOf(6, 28, 50),
    )

    private fun dataCodewords(version: Int, ecc: Ecc) = TABLE.getValue(version).getValue(ecc).first

    private fun pickVersion(dataBytes: Int, ecc: Ecc): Int {
        for (v in 1..10) {
            val headerBits = 4 + if (v <= 9) 8 else 16
            val need = headerBits + dataBytes * 8
            if (need <= dataCodewords(v, ecc) * 8) return v
        }
        error("二维码内容太长（${dataBytes} 字节），只支持到版本 10")
    }

    // ---- 纠错 ----

    private fun addEcc(data: ByteArray, version: Int, ecc: Ecc): ByteArray {
        val (dataCount, eccPerBlock, blocks) = TABLE.getValue(version).getValue(ecc)
        val raw = data.copyOf(dataCount)
        val perBlock = dataCount / blocks
        val out = ByteArray(dataCount + eccPerBlock * blocks)
        raw.copyInto(out, 0, 0, dataCount)
        var offset = dataCount
        for (b in 0 until blocks) {
            val chunk = raw.copyOfRange(b * perBlock, (b + 1) * perBlock)
            val e = rsEncode(chunk, eccPerBlock)
            e.copyInto(out, offset)
            offset += eccPerBlock
        }
        return out
    }

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    /** Reed–Solomon：生成多项式 (x - a^0)(x - a^1)…(x - a^{n-1})。 */
    private fun rsEncode(data: ByteArray, eccLen: Int): ByteArray {
        var gen = intArrayOf(1)
        for (i in 0 until eccLen) {
            val next = IntArray(gen.size + 1)
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], EXP[i])
            }
            gen = next
        }
        val res = IntArray(eccLen)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor res[0]
            System.arraycopy(res, 1, res, 0, eccLen - 1)
            res[eccLen - 1] = 0
            for (i in 0 until eccLen) res[i] = res[i] xor gfMul(gen[i + 1], factor)
        }
        return ByteArray(eccLen) { res[it].toByte() }
    }

    // ---- 画矩阵 ----

    private fun buildMatrix(codewords: ByteArray, version: Int, ecc: Ecc, mask: Int): Matrix {
        val size = version * 4 + 17
        val cells = BooleanArray(size * size)
        val reserved = BooleanArray(size * size)

        fun set(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                cells[y * size + x] = dark
                reserved[y * size + x] = true
            }
        }

        // 定位图形 + 分隔符
        for (i in 0 until 8) {
            for (j in 0 until 8) {
                val dark = (i == 0 || i == 7 || j == 0 || j == 7) &&
                    !(i == 7 || j == 7) && (i in 0..6 && j in 0..6)
                set(j, i, dark)
                set(size - 1 - j, i, dark)
                set(j, size - 1 - i, dark)
            }
        }
        // 定位图形内部 3x3
        for (y in 0..6) for (x in 0..6) {
            val dark = (x == 0 || x == 6 || y == 0 || y == 6 || (x in 2..4 && y in 2..4))
            set(x, y, dark)
            set(size - 7 + x, y, dark)
            set(x, size - 7 + y, dark)
        }
        // 对齐图形：版本 2 起每个版本都有，位置是标准表（不画会让数据区错位）
        val align = ALIGN.getOrNull(version - 1).orEmpty()
        for (cy in align) for (cx in align) {
            // 落在三个定位图形角上的不画
            if ((cx == 6 && cy == 6) || (cx == 6 && cy == size - 7) || (cx == size - 7 && cy == 6)) continue
            for (dy in -2..2) for (dx in -2..2) {
                val dark = maxOf(Math.abs(dx), Math.abs(dy)) != 1
                set(cx + dx, cy + dy, dark)
            }
        }
        // 定时图形
        for (i in 8 until size - 8) {
            set(i, 6, i % 2 == 0)
            set(6, i, i % 2 == 0)
        }
        // 版本信息（版本 ≥ 7）
        if (version >= 7) {
            val info = versionInfoBits(version)
            for (i in 0 until 18) {
                val bit = (info shr i) and 1 == 1
                val a = size - 11 + i % 3
                val b = i / 3
                set(a, b, bit)
                set(b, a, bit)
            }
        }
        // 格式信息占位（先占位，最后填真值）
        for (i in 0 until 9) {
            if (i != 6) set(8, i, false)   // (8,6) 是定时图形，不能被占位覆盖
            if (i != 6) set(i, 8, false)   // (6,8) 同理
        }
        for (i in 0 until 8) {
            set(size - 1 - i, 8, false)
            set(8, size - 1 - i, false)
        }
        set(8, size - 8, true) // 固定的黑点

        // 数据区（之字形，从右下往上）
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var upward = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col-- // 跳过定时图形那一列
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val x = col - dx
                    if (reserved[y * size + x]) continue
                    val bit = if (bitIndex < totalBits) {
                        (codewords[bitIndex / 8].toInt() shr (7 - bitIndex % 8)) and 1 == 1
                    } else false
                    cells[y * size + x] = bit
                    bitIndex++
                }
            }
            upward = !upward
            col -= 2
        }

        // 掩码
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (reserved[y * size + x]) continue
                if (maskAt(mask, x, y)) cells[y * size + x] = !cells[y * size + x]
            }
        }

        // 格式信息（纠错等级 + 掩码）：位序按 qrcode.js 的布局，逐格对拍过
        val format = formatBits(ecc, mask)
        for (i in 0..14) {
            val bit = (format shr i) and 1 == 1
            // 横向（第 8 行）
            val x = when { i < 8 -> size - 1 - i; i == 8 -> 7; else -> 14 - i }
            cells[8 * size + x] = bit
            // 纵向（第 8 列）
            val y = when { i < 6 -> i; i < 8 -> i + 1; else -> size - 15 + i }
            cells[y * size + 8] = bit
        }
        return Matrix(size, cells)
    }

    private fun maskAt(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (x / 3 + y / 2) % 2 == 0
        5 -> (x * y) % 2 + (x * y) % 3 == 0
        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
        else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
    }

    private fun formatBits(ecc: Ecc, mask: Int): Int {
        val data = (ecc.formatBits shl 3) or mask
        var rem = data shl 10
        while (Integer.SIZE - 1 - Integer.numberOfLeadingZeros(rem) >= 10) {
            rem = rem xor (0x537 shl (Integer.SIZE - 1 - Integer.numberOfLeadingZeros(rem) - 10))
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    private fun versionInfoBits(version: Int): Int {
        var rem = version shl 12
        while (Integer.SIZE - 1 - Integer.numberOfLeadingZeros(rem) >= 12) {
            rem = rem xor (0x1F25 shl (Integer.SIZE - 1 - Integer.numberOfLeadingZeros(rem) - 12))
        }
        return (version shl 12) or rem
    }

    private class BitBuffer {
        private val bits = ArrayList<Boolean>(1024)
        val length get() = bits.size
        fun put(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value shr i) and 1 == 1)
        }
        fun toBytes(): ByteArray {
            val out = ByteArray((bits.size + 7) / 8)
            bits.forEachIndexed { i, b -> if (b) out[i / 8] = (out[i / 8].toInt() or (1 shl (7 - i % 8))).toByte() }
            return out
        }
    }
}
