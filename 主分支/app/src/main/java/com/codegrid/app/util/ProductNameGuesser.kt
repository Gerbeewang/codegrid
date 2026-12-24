package com.codegrid.app.util

/**
 * 从 OCR 识别出的文字行中挑选最像「商品名称」的一行。
 *
 * 拍照识别封面时，画面里往往同时有品牌、品名、规格、净含量、条码数字、价格等文字。
 * 这里用启发式规则打分：中文品名 / 英文品名优先，条码数字、价格、规格、日期等降权，
 * 纯标点、纯数字、过短或过长的行直接丢弃。
 *
 * 纯 Kotlin 实现，便于在本地 JVM 单元测试中覆盖各种包装文字。
 */
object ProductNameGuesser {

    private val BARCODE_LIKE = Regex("^[0-9\\s\\-]{8,}$")
    private val PRICE_LIKE = Regex("^[¥￥$€£]?\\s*[0-9]+([.,][0-9]{1,2})?\\s*(元|RMB|CNY)?$", RegexOption.IGNORE_CASE)
    private val SPEC_LIKE = Regex(
        "^(净含量|净重|规格|型号|执行标准|生产日期|保质期|贮藏|配料|生产商|制造商|产地|地址|电话|SC|QS|GB|DB|NY|QB)[:：]?.*",
        RegexOption.IGNORE_CASE
    )
    private val FLAVOR_NOISE = Regex(
        "^(净含量|净重|规格|型号|生产日期|保质期|配料|生产商|制造商|产地|地址|电话|执行标准|营养成分).*"
    )
    private val PURE_LATIN_OR_DIGIT = Regex("^[A-Za-z0-9\\s\\-_.+/%()（）:：]+$")

    /**
     * 从 OCR 文本行中选出最像商品名称的一行；没有合适的行返回 null。
     *
     * @param lines OCR 识别出的原始文本行（可能包含空行 / 噪声）
     */
    fun guess(lines: List<String>): String? {
        val scored = lines
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line -> score(line)?.let { score -> line to score } }
        return scored.maxByOrNull { it.second }?.first
    }

    /** 对单行文本打分；返回 null 表示这行不可能作为名称（直接丢弃）。 */
    fun score(raw: String): Float? {
        val text = raw.trim()
        if (text.length < 2) return null
        if (text.length > 30) return null
        if (BARCODE_LIKE.matches(text)) return null
        if (PRICE_LIKE.matches(text)) return null
        if (SPEC_LIKE.matches(text)) return null

        var score = 0f
        val hanCount = text.count { it.code in 0x4E00..0x9FFF }
        val latinCount = text.count { it in 'A'..'Z' || it in 'a'..'z' }
        val digitCount = text.count { it.isDigit() }
        val symbolCount = text.count { !it.isLetterOrDigit() && !it.isWhitespace() }

        // 中文品名最常见：含汉字优先，但不能整行都是规格 / 说明类文字
        if (hanCount > 0) {
            score += 6f + minOf(hanCount, 8) * 0.5f
            // 混合少量数字 / 拉丁的（如「3M 胶带」「维生素C」）依然不错
            if (latinCount > 0) score += 0.5f
        } else if (latinCount > 0) {
            // 纯英文名（如 CoffeeBean、iPhone 15）：长度适中加分，全大写或超短降权
            if (PURE_LATIN_OR_DIGIT.matches(text)) {
                score += 4f
                val letters = text.count { it.isLetter() }
                if (letters >= 3) score += 1.5f
                if (text.all { it.isUpperCase() || it.isDigit() }) score -= 1f
            } else {
                score += 3f
            }
        } else {
            // 几乎没有字母（符号 / 数字组合）不像商品名
            return null
        }

        // 数字过多（价格 / 规格 / 日期 / 条码残余）降权
        if (digitCount >= 4) score -= 4f
        else if (digitCount >= 2) score -= 1f
        if (digitCount == 0) score += 0.5f

        // 符号太多（促销文案、二维码残留、分隔线）降权
        if (symbolCount >= 3) score -= 2f
        if (text.startsWith("￥") || text.startsWith("¥") || text.startsWith("$")) score -= 3f

        // 常见营销词 / 说明词靠后
        if (FLAVOR_NOISE.containsMatchIn(text)) score -= 2f
        if (text.contains("条码") || text.contains("电话") || text.contains("地址") || text.contains("网址")) score -= 3f
        if (text.contains("www.", ignoreCase = true) || text.contains("http", ignoreCase = true)) return null

        // 单个汉字 + 标点（如「香」「甜」）信息量太低
        if (hanCount == 1 && text.length <= 2) score -= 2f

        return score
    }
}
