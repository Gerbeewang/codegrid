package com.codegrid.app

import com.codegrid.app.util.ProductNameGuesser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OCR 文本里猜商品名的启发式规则测试。
 */
class ProductNameGuesserTest {

    @Test
    fun guess_picksChineseProductNameOverNoise() {
        val lines = listOf(
            "¥12.50",
            "6901234567890",
            "净含量：500g",
            "农夫山泉 饮用天然水",
            "生产日期 2026/01/01"
        )
        assertEquals("农夫山泉 饮用天然水", ProductNameGuesser.guess(lines))
    }

    @Test
    fun guess_picksEnglishProductName() {
        val lines = listOf(
            "$4.99",
            "NET WT 200g",
            "CoffeeBean Roasted",
            "2026-01-01"
        )
        assertEquals("CoffeeBean Roasted", ProductNameGuesser.guess(lines))
    }

    @Test
    fun guess_returnsNullForNoiseOnly() {
        val lines = listOf("", "  ", "1234567890123", "¥9.9", "净含量 250ml")
        assertNull(ProductNameGuesser.guess(lines))
    }

    @Test
    fun score_filtersBarcodePriceAndSpecLines() {
        assertNull(ProductNameGuesser.score("6901234567890"))
        assertNull(ProductNameGuesser.score("￥19.90"))
        assertNull(ProductNameGuesser.score("净含量：500g"))
        assertNull(ProductNameGuesser.score("A"))
    }

    @Test
    fun score_prefersLongerChineseName() {
        val a = ProductNameGuesser.score("牛奶")!!
        val b = ProductNameGuesser.score("伊利纯牛奶 250ml")!!
        assertTrue(b > a)
    }
}
