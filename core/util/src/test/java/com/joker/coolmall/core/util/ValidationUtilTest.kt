package com.joker.coolmall.core.util

import com.joker.coolmall.core.util.validation.ValidationUtil
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationUtilTest {
    @Test
    fun `SMS codes need six digits and preserve leading zeros`() {
        assertTrue(ValidationUtil.isValidSmsCode("091827"))
        listOf("", "0918", "09182", "0918273", "09182a", "０９１８２７").forEach {
            assertFalse(ValidationUtil.isValidSmsCode(it))
        }
    }

    @Test
    fun `image codes still have four characters`() {
        assertTrue(ValidationUtil.isValidImageCode("A1B2"))
        assertFalse(ValidationUtil.isValidImageCode("091827"))
    }
}
