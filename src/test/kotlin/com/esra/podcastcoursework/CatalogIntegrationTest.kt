package com.esra.podcastcoursework

import com.esra.podcastcoursework.dto.*
import com.esra.podcastcoursework.repository.*
import com.esra.podcastcoursework.service.*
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
        "spring.datasource.url=jdbc:h2:mem:catalog_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
    ]
)
@Transactional
class CatalogIntegrationTest {

    @Autowired
    lateinit var podcasts: Podcasts

    @Autowired
    lateinit var episodes: Episodes

    @Autowired
    lateinit var listeners: Listeners

    @Autowired
    lateinit var subscriptions: Subscriptions

    @Autowired
    lateinit var ratings: Ratings

    @Autowired
    lateinit var listenerRepository: ListenerRepository

    @Autowired
    lateinit var encoder: PasswordEncoder

    // ==========================================
    // Вспомогательные методы
    // ==========================================

    private fun createPodcast(): PodcastView {
        return podcasts.create(
            PodcastInput(
                "Мир программирования",
                "Подкаст о современных технологиях"
            )
        )
    }

    private fun createListener(): ListenerView {
        return listeners.create(
            ListenerInput(
                "integration@example.test",
                "Test Listener",
                "Kotlin2026"
            )
        )
    }

    private fun createEpisode(): EpisodeView {
        val podcast = createPodcast()

        return episodes.create(
            EpisodeInput(
                "Введение в Kotlin",
                "https://example.test/kotlin.mp3",
                podcast.id
            )
        )
    }

    // ==========================================
    // 1. Тестирование подкастов
    // ==========================================

    // Тест 1. Создание подкаста
    @Test
    fun podcastShouldBeCreatedSuccessfully() {

        val podcast = createPodcast()

        assertTrue(podcast.id > 0)

        assertEquals(
            "Мир программирования",
            podcast.title
        )

        assertEquals(
            podcast,
            podcasts.get(podcast.id)
        )
    }

    // Тест 2. Обновление подкаста
    @Test
    fun podcastShouldBeUpdatedSuccessfully() {

        val podcast = createPodcast()

        val updated = podcasts.update(
            podcast.id,
            PodcastInput(
                "Искусственный интеллект",
                "Обновленное описание"
            )
        )

        assertEquals(podcast.id, updated.id)

        assertEquals(
            "Искусственный интеллект",
            updated.title
        )

        assertEquals(
            "Обновленное описание",
            podcasts.get(podcast.id).description
        )
    }

    // Тест 3. Удаление подкаста
    @Test
    fun podcastShouldBeDeletedSuccessfully() {

        val podcast = createPodcast()

        podcasts.delete(podcast.id)

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            podcasts.get(podcast.id)
        }

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.statusCode
        )
    }

    // ==========================================
    // 2. Тестирование эпизодов
    // ==========================================

    // Тест 4. Создание эпизода
    @Test
    fun episodeShouldBeCreatedSuccessfully() {

        val podcast = createPodcast()

        val episode = episodes.create(
            EpisodeInput(
                "Основы Spring Boot",
                "https://example.test/spring.mp3",
                podcast.id
            )
        )

        assertTrue(episode.id > 0)

        assertEquals(
            "Основы Spring Boot",
            episode.title
        )

        assertEquals(
            podcast.id,
            episode.podcastId
        )

        assertEquals(
            episode,
            episodes.get(episode.id)
        )
    }

    // Тест 5. Проверка некорректной ссылки
    @Test
    fun invalidAudioUrlShouldBeRejected() {

        val podcast = createPodcast()

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            episodes.create(
                EpisodeInput(
                    "Тестовый эпизод",
                    "invalid-url",
                    podcast.id
                )
            )
        }

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.statusCode
        )
    }

    // Тест 6. Получение эпизодов подкаста
    @Test
    fun episodesShouldBeFilteredByPodcast() {

        val firstPodcast = createPodcast()

        val secondPodcast = podcasts.create(
            PodcastInput(
                "Другой подкаст",
                "Описание"
            )
        )

        val firstEpisode = episodes.create(
            EpisodeInput(
                "Первый эпизод",
                "https://example.test/first.mp3",
                firstPodcast.id
            )
        )

        episodes.create(
            EpisodeInput(
                "Второй эпизод",
                "https://example.test/second.mp3",
                secondPodcast.id
            )
        )

        val result = episodes.byPodcast(firstPodcast.id)

        assertEquals(1, result.size)

        assertEquals(
            firstEpisode.id,
            result.single().id
        )
    }

    // ==========================================
    // 3. Тестирование пользователей
    // ==========================================

    // Тест 7. Нормализация электронной почты
    @Test
    fun listenerEmailShouldBeNormalized() {

        val listener = listeners.create(
            ListenerInput(
                "  USER@EXAMPLE.TEST  ",
                "Test User",
                "Kotlin2026"
            )
        )

        assertEquals(
            "user@example.test",
            listener.email
        )
    }

    // Тест 8. Проверка хеширования пароля
    @Test
    fun listenerPasswordShouldBeHashed() {

        val listener = createListener()

        val saved = listenerRepository
            .findById(listener.id)
            .orElseThrow()

        assertNotEquals(
            "Kotlin2026",
            saved.passwordHash
        )

        assertTrue(
            encoder.matches(
                "Kotlin2026",
                saved.passwordHash
            )
        )

        assertFalse(
            encoder.matches(
                "WrongPassword",
                saved.passwordHash
            )
        )
    }

    // Тест 9. Отклонение пароля из пробелов
    @Test
    fun blankListenerPasswordShouldBeRejected() {

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            listeners.create(
                ListenerInput(
                    "blank@example.test",
                    "Test User",
                    " ".repeat(8)
                )
            )
        }

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.statusCode
        )

        assertEquals(
            PasswordPolicy.ERROR_MESSAGE,
            exception.reason
        )
    }

    // ==========================================
    // 4. Тестирование подписок
    // ==========================================

    // Тест 10. Создание подписки
    @Test
    fun subscriptionShouldBeCreatedSuccessfully() {

        val listener = createListener()
        val podcast = createPodcast()

        val subscription = subscriptions.create(
            SubscriptionInput(
                listener.id,
                podcast.id
            )
        )

        assertTrue(subscription.id > 0)

        assertEquals(
            listener.id,
            subscription.listenerId
        )

        assertEquals(
            podcast.id,
            subscription.podcastId
        )

        assertEquals(
            subscription,
            subscriptions.get(subscription.id)
        )
    }

    // Тест 11. Подписка несуществующего пользователя
    @Test
    fun subscriptionWithMissingListenerShouldFail() {

        val podcast = createPodcast()

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            subscriptions.create(
                SubscriptionInput(
                    999999L,
                    podcast.id
                )
            )
        }

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.statusCode
        )
    }

    // Тест 12. Удаление подписки
    @Test
    fun subscriptionShouldBeDeletedSuccessfully() {

        val listener = createListener()
        val podcast = createPodcast()

        val subscription = subscriptions.create(
            SubscriptionInput(
                listener.id,
                podcast.id
            )
        )

        subscriptions.delete(subscription.id)

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            subscriptions.get(subscription.id)
        }

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.statusCode
        )
    }

    // ==========================================
    // 5. Тестирование оценок
    // ==========================================

    // Тест 13. Создание оценки
    @Test
    fun ratingShouldBeCreatedSuccessfully() {

        val listener = createListener()
        val episode = createEpisode()

        val rating = ratings.create(
            RatingInput(
                listener.id,
                episode.id,
                5
            )
        )

        assertTrue(rating.id > 0)

        assertEquals(5, rating.score)

        assertEquals(
            listener.id,
            rating.listenerId
        )

        assertEquals(
            episode.id,
            rating.episodeId
        )

        assertEquals(
            rating,
            ratings.get(rating.id)
        )
    }

    // Тест 14. Проверка нижней границы оценки
    @Test
    fun ratingBelowOneShouldBeRejected() {

        val listener = createListener()
        val episode = createEpisode()

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            ratings.create(
                RatingInput(
                    listener.id,
                    episode.id,
                    0
                )
            )
        }

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.statusCode
        )
    }

    // Тест 15. Проверка верхней границы оценки
    @Test
    fun ratingAboveFiveShouldBeRejected() {

        val listener = createListener()
        val episode = createEpisode()

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            ratings.create(
                RatingInput(
                    listener.id,
                    episode.id,
                    6
                )
            )
        }

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.statusCode
        )
    }
}