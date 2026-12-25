package com.esra.podcastcoursework.service

// Единая политика проверки паролей
object PasswordPolicy {

    const val MIN_LENGTH = 8
    const val MAX_BYTES = 72

    // Проверка корректности пароля
    fun isValid(password: String): Boolean {
        return password.isNotBlank() &&
                password.length >= MIN_LENGTH &&
                password.toByteArray(Charsets.UTF_8).size <= MAX_BYTES
    }

    // Сообщение об ошибке
    const val ERROR_MESSAGE =
        "Password must contain at least 8 characters, " +
                "a non-whitespace character and at most 72 bytes"
}