package com.esra.podcastcoursework.config

import com.esra.podcastcoursework.entity.*
import com.esra.podcastcoursework.repository.*
import com.esra.podcastcoursework.service.PasswordPolicy
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Profile("demo")
class DemoData(
    private val listeners: ListenerRepository,
    private val podcasts: PodcastRepository,
    private val episodes: EpisodeRepository,
    private val encoder: PasswordEncoder,

    @Value("\${PODCAST_DEMO_PASSWORD}")
    private val password: String

) : ApplicationRunner {

    @Transactional
    override fun run(args: ApplicationArguments) {

        // Централизованная проверка демонстрационного пароля
        require(PasswordPolicy.isValid(password)) {
            PasswordPolicy.ERROR_MESSAGE
        }

        // Создание администратора
        if (listeners.findByEmail("admin@example.test") == null) {

            listeners.save(
                Listener(
                    "admin@example.test",
                    "Demo administrator",
                    requireNotNull(encoder.encode(password)),
                    true
                )
            )
        }

        // Создание обычного пользователя
        if (listeners.findByEmail("listener@example.test") == null) {

            listeners.save(
                Listener(
                    "listener@example.test",
                    "Demo listener",
                    requireNotNull(encoder.encode(password)),
                    false
                )
            )
        }

        // Создание демонстрационного подкаста
        if (podcasts.count() == 0L) {

            val podcast = podcasts.save(
                Podcast(
                    "Технологии без сложностей",
                    "Демонстрационный подкаст"
                )
            )

            // Создание демонстрационного эпизода
            episodes.save(
                Episode(
                    "Введение",
                    "https://example.test/intro.mp3",
                    podcast
                )
            )
        }
    }
}