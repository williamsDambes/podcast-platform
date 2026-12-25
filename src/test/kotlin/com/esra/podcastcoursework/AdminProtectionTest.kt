package com.esra.podcastcoursework

import com.esra.podcastcoursework.entity.Listener
import com.esra.podcastcoursework.repository.ListenerRepository
import com.esra.podcastcoursework.service.Listeners
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:admin_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
    ]
)
@Transactional
class AdminProtectionTest {

    @Autowired
    lateinit var listeners: Listeners

    @Autowired
    lateinit var repository: ListenerRepository

    @Autowired
    lateinit var encoder: PasswordEncoder

    // Создание тестового пользователя
    private fun createUser(
        email: String,
        admin: Boolean
    ): Listener {

        return repository.saveAndFlush(
            Listener(
                email,
                "Test User",
                requireNotNull(
                    encoder.encode("TestPassword2026")
                ),
                admin
            )
        )
    }

    // Тест 1. Запрет удаления последнего администратора
    @Test
    fun lastAdministratorCannotBeDeleted() {

        val admin = createUser(
            "admin1@example.test",
            true
        )

        assertEquals(
            1L,
            repository.countByAdminTrue()
        )

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            listeners.delete(admin.id)
        }

        assertEquals(
            HttpStatus.CONFLICT,
            exception.statusCode
        )

        assertEquals(
            "Cannot delete the last administrator",
            exception.reason
        )

        assertTrue(
            repository.existsById(admin.id)
        )
    }

    // Тест 2. Удаление обычного пользователя
    @Test
    fun ordinaryListenerCanBeDeleted() {

        val user = createUser(
            "ordinary@example.test",
            false
        )

        listeners.delete(user.id)

        assertFalse(
            repository.existsById(user.id)
        )
    }

    // Тест 3. Удаление одного из двух администраторов
    @Test
    fun administratorCanBeDeletedWhenAnotherExists() {

        val firstAdmin = createUser(
            "first@example.test",
            true
        )

        val secondAdmin = createUser(
            "second@example.test",
            true
        )

        assertEquals(
            2L,
            repository.countByAdminTrue()
        )

        listeners.delete(firstAdmin.id)

        assertFalse(
            repository.existsById(firstAdmin.id)
        )

        assertTrue(
            repository.existsById(secondAdmin.id)
        )

        assertEquals(
            1L,
            repository.countByAdminTrue()
        )
    }
}