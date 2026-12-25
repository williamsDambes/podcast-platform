package com.esra.podcastcoursework

import com.esra.podcastcoursework.entity.Listener
import com.esra.podcastcoursework.repository.ListenerRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import org.springframework.web.filter.DelegatingFilterProxy

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:session_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
    ]
)
@Transactional
class SessionSecurityTest {

    @Autowired
    lateinit var context: WebApplicationContext

    @Autowired
    lateinit var repository: ListenerRepository

    @Autowired
    lateinit var encoder: PasswordEncoder

    private lateinit var mvc: MockMvc

    // Настройка тестового окружения
    @BeforeEach
    fun setup() {

        mvc = MockMvcBuilders
            .webAppContextSetup(context)
            .addFilters<DefaultMockMvcBuilder>(
                DelegatingFilterProxy(
                    "springSecurityFilterChain",
                    context
                )
            )
            .build()
    }

    // Создание тестового пользователя
    private fun createUser(
        email: String,
        admin: Boolean = false
    ): Listener {

        return repository.saveAndFlush(
            Listener(
                email,
                "Session Test User",
                requireNotNull(
                    encoder.encode("TestPassword2026")
                ),
                admin
            )
        )
    }

    // Авторизация пользователя
    private fun login(email: String): MockHttpSession {

        val body = """
            {
                "email": "$email",
                "password": "TestPassword2026"
            }
        """.trimIndent()

        val result = mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
        )
            .andExpect(status().isOk)
            .andReturn()

        return result.request.getSession(false)
                as MockHttpSession
    }

    // ==========================================
    // Тест 1. Действительная сессия
    // ==========================================

    @Test
    fun validSessionShouldAllowAccess() {

        val user = createUser(
            "valid@example.test"
        )

        val session = login(user.email)

        mvc.perform(
            get("/api/podcasts")
                .session(session)
        )
            .andExpect(status().isOk)

        assertFalse(session.isInvalid)
    }

    // ==========================================
    // Тест 2. Удаление пользователя
    // ==========================================

    @Test
    fun deletedUserShouldLoseAccess() {

        val user = createUser(
            "deleted@example.test"
        )

        val session = login(user.email)

        // Проверка доступа до удаления
        mvc.perform(
            get("/api/podcasts")
                .session(session)
        )
            .andExpect(status().isOk)

        // Удаление пользователя
        repository.delete(user)
        repository.flush()

        // Проверка доступа после удаления
        mvc.perform(
            get("/api/podcasts")
                .session(session)
        )
            .andExpect(status().isUnauthorized)

        assertTrue(session.isInvalid)
    }

    // ==========================================
    // Тест 3. Изменение электронной почты
    // ==========================================

    @Test
    fun changedEmailShouldInvalidateSession() {

        val user = createUser(
            "oldemail@example.test"
        )

        val session = login(user.email)

        user.email = "newemail@example.test"

        repository.saveAndFlush(user)

        mvc.perform(
            get("/api/podcasts")
                .session(session)
        )
            .andExpect(status().isUnauthorized)

        assertTrue(session.isInvalid)
    }

    // ==========================================
    // Тест 4. Изменение роли пользователя
    // ==========================================

    @Test
    fun changedRoleShouldInvalidateSession() {

        val user = createUser(
            "role@example.test",
            true
        )

        val session = login(user.email)

        // Проверка прав администратора
        mvc.perform(
            get("/api/users")
                .session(session)
        )
            .andExpect(status().isOk)

        // Изменение роли
        user.admin = false

        repository.saveAndFlush(user)

        // Проверка завершения старой сессии
        mvc.perform(
            get("/api/users")
                .session(session)
        )
            .andExpect(status().isUnauthorized)

        assertTrue(session.isInvalid)

        // Повторный вход с новой ролью
        val newSession = login(user.email)

        mvc.perform(
            get("/api/users")
                .session(newSession)
        )
            .andExpect(status().isForbidden)
    }

    // ==========================================
    // Тест 5. Повторное создание пользователя
    // ==========================================

    @Test
    fun recreatedAccountShouldRejectOldSession() {

        val originalUser = createUser(
            "recreated@example.test"
        )

        val session = login(originalUser.email)

        val originalId = originalUser.id

        repository.delete(originalUser)
        repository.flush()

        // Создание новой записи с тем же email
        val newUser = createUser(
            "recreated@example.test"
        )

        assertNotEquals(
            originalId,
            newUser.id
        )

        // Старая сессия должна быть отклонена
        mvc.perform(
            get("/api/podcasts")
                .session(session)
        )
            .andExpect(status().isUnauthorized)

        assertTrue(session.isInvalid)

        // Новый пользователь может авторизоваться
        val newSession = login(newUser.email)

        mvc.perform(
            get("/api/podcasts")
                .session(newSession)
        )
            .andExpect(status().isOk)
    }
}