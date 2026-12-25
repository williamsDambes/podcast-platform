package com.esra.podcastcoursework

import com.esra.podcastcoursework.service.PasswordPolicy
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PasswordPolicyTest {

    // Проверка корректного пароля
    @Test
    fun validPasswordShouldBeAccepted() {
        assertTrue(PasswordPolicy.isValid("Kotlin2026"))
    }

    // Проверка пустого пароля
    @Test
    fun emptyPasswordShouldBeRejected() {
        assertFalse(PasswordPolicy.isValid(""))
    }

    // Проверка пароля из пробелов
    @Test
    fun blankPasswordShouldBeRejected() {
        assertFalse(PasswordPolicy.isValid(" ".repeat(8)))
    }

    // Проверка слишком короткого пароля
    @Test
    fun shortPasswordShouldBeRejected() {
        assertFalse(PasswordPolicy.isValid("1234567"))
    }

    // Проверка минимально допустимой длины
    @Test
    fun minimumLengthPasswordShouldBeAccepted() {
        assertTrue(PasswordPolicy.isValid("12345678"))
    }

    // Проверка превышения ограничения BCrypt
    @Test
    fun passwordOver72BytesShouldBeRejected() {
        assertFalse(PasswordPolicy.isValid("a".repeat(73)))
    }
}