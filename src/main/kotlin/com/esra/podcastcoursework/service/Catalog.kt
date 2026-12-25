package com.esra.podcastcoursework.service

import com.esra.podcastcoursework.dto.*
import com.esra.podcastcoursework.entity.*
import com.esra.podcastcoursework.entity.Record
import com.esra.podcastcoursework.repository.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.net.URI
import java.util.Locale

// Общий интерфейс CRUD
interface Crud<I, O> {

    fun list(): List<O>

    fun get(id: Long): O

    fun create(input: I): O

    fun update(id: Long, input: I): O

    fun delete(id: Long)
}

// Поиск записи по идентификатору
fun <E : Record> JpaRepository<E, Long>.required(id: Long): E =
    findById(id).orElseThrow {
        ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Record $id not found"
        )
    }

// Базовый сервис CRUD
@Transactional
abstract class JpaCrud<E : Record, I, O>(
    private val repository: JpaRepository<E, Long>
) : Crud<I, O> {

    protected abstract fun map(entity: E): O

    protected abstract fun apply(input: I, current: E?): E

    @Transactional(readOnly = true)
    override fun list(): List<O> =
        repository.findAll().map(::map)

    @Transactional(readOnly = true)
    override fun get(id: Long): O =
        map(repository.required(id))

    override fun create(input: I): O =
        map(
            repository.saveAndFlush(
                apply(input, null)
            )
        )

    override fun update(id: Long, input: I): O =
        map(
            repository.saveAndFlush(
                apply(input, repository.required(id))
            )
        )

    override fun delete(id: Long) {
        repository.delete(repository.required(id))
        repository.flush()
    }
}

// Проверка входных данных
private fun validate(condition: Boolean, message: String) {

    if (!condition) {
        throw ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            message
        )
    }
}

// ==========================================
// Сервис управления подкастами
// ==========================================

@Service
class Podcasts(
    private val podcasts: PodcastRepository
) : JpaCrud<Podcast, PodcastInput, PodcastView>(podcasts) {

    override fun map(entity: Podcast) =
        PodcastView(
            entity.id,
            entity.title,
            entity.description
        )

    override fun apply(
        input: PodcastInput,
        current: Podcast?
    ): Podcast {

        validate(
            input.title.isNotBlank() &&
                    input.title.length <= 255,
            "Title must have 1–255 characters"
        )

        validate(
            input.description.length <= 255,
            "Description must have at most 255 characters"
        )

        return (
                current ?: Podcast(
                    input.title.trim(),
                    input.description
                )
                ).apply {
                title = input.title.trim()
                description = input.description
            }
    }

    // Поиск подкастов по названию
    @Transactional(readOnly = true)
    fun search(title: String): List<PodcastView> =
        podcasts.findByTitleContainingIgnoreCase(
            title.trim()
        ).map(::map)
}

// ==========================================
// Сервис управления эпизодами
// ==========================================

@Service
class Episodes(
    private val episodes: EpisodeRepository,
    private val podcasts: PodcastRepository
) : JpaCrud<Episode, EpisodeInput, EpisodeView>(episodes) {

    override fun map(entity: Episode) =
        EpisodeView(
            entity.id,
            entity.title,
            entity.audioUrl,
            entity.podcast.id
        )

    override fun apply(
        input: EpisodeInput,
        current: Episode?
    ): Episode {

        // Проверка названия эпизода
        validate(
            input.title.isNotBlank() &&
                    input.title.length <= 255,
            "Invalid title"
        )

        // Проверка ссылки на аудиофайл
        val audio = runCatching {
            URI(input.audioUrl)
        }.getOrNull()

        validate(
            audio?.scheme in setOf("http", "https") &&
                    audio?.host != null &&
                    input.audioUrl.length <= 255,
            "Invalid audio URL"
        )

        val podcast = podcasts.required(input.podcastId)

        return (
                current ?: Episode(
                    input.title.trim(),
                    input.audioUrl,
                    podcast
                )
                ).apply {
                title = input.title.trim()
                audioUrl = input.audioUrl
                this.podcast = podcast
            }
    }

    // Получение эпизодов конкретного подкаста
    @Transactional(readOnly = true)
    fun byPodcast(id: Long): List<EpisodeView> {

        podcasts.required(id)

        return episodes.findByPodcastId(id).map(::map)
    }
}

// ==========================================
// Сервис управления пользователями
// ==========================================

@Service
class Listeners(
    private val listenerRepository: ListenerRepository,
    private val encoder: PasswordEncoder
) : JpaCrud<Listener, ListenerInput, ListenerView>(
    listenerRepository
) {

    override fun map(entity: Listener) =
        ListenerView(
            entity.id,
            entity.email,
            entity.name
        )

    override fun apply(
        input: ListenerInput,
        current: Listener?
    ): Listener {

        // Нормализация электронной почты
        val normalized =
            input.email.trim().lowercase(Locale.ROOT)

        // Проверка электронной почты
        validate(
            normalized.length <= 255 &&
                    normalized.matches(
                        Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                    ),
            "Invalid email"
        )

        // Проверка имени пользователя
        validate(
            input.name.isNotBlank() &&
                    input.name.length <= 255,
            "Invalid name"
        )

        // Централизованная проверка пароля
        validate(
            PasswordPolicy.isValid(input.password),
            PasswordPolicy.ERROR_MESSAGE
        )

        // Хеширование пароля
        val hash = requireNotNull(
            encoder.encode(input.password)
        )

        return (
                current ?: Listener(
                    normalized,
                    input.name.trim(),
                    hash
                )
                ).apply {

                email = normalized
                name = input.name.trim()
                passwordHash = hash
            }
    }

    // Защита последнего администратора от удаления
    @Transactional
    override fun delete(id: Long) {

        // Получение пользователя
        val listener = listenerRepository.required(id)

        // Проверка роли пользователя
        if (listener.admin) {

            // Блокировка записей администраторов
            val administrators =
                listenerRepository.findAllByAdminTrueOrderByIdAsc()

            // Проверка существования администратора
            if (administrators.none { it.id == id }) {

                throw ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Record $id not found"
                )
            }

            // Запрет удаления последнего администратора
            if (administrators.size <= 1) {

                throw ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete the last administrator"
                )
            }
        }

        // Удаление пользователя
        super.delete(id)
    }
}

// ==========================================
// Сервис управления подписками
// ==========================================

@Service
class Subscriptions(
    repository: SubscriptionRepository,
    private val listeners: ListenerRepository,
    private val podcasts: PodcastRepository
) : JpaCrud<Subscription, SubscriptionInput, SubscriptionView>(
    repository
) {

    override fun map(entity: Subscription) =
        SubscriptionView(
            entity.id,
            entity.listener.id,
            entity.podcast.id
        )

    override fun apply(
        input: SubscriptionInput,
        current: Subscription?
    ): Subscription {

        // Проверка существования пользователя
        val owner = listeners.required(input.listenerId)

        // Проверка существования подкаста
        val show = podcasts.required(input.podcastId)

        return (
                current ?: Subscription(
                    owner,
                    show
                )
                ).apply {

                listener = owner
                podcast = show
            }
    }
}

// ==========================================
// Сервис управления оценками
// ==========================================

@Service
class Ratings(
    repository: RatingRepository,
    private val listeners: ListenerRepository,
    private val episodes: EpisodeRepository
) : JpaCrud<Rating, RatingInput, RatingView>(
    repository
) {

    override fun map(entity: Rating) =
        RatingView(
            entity.id,
            entity.listener.id,
            entity.episode.id,
            entity.score
        )

    override fun apply(
        input: RatingInput,
        current: Rating?
    ): Rating {

        // Проверка диапазона оценки
        validate(
            input.score in 1..5,
            "Score must be between 1 and 5"
        )

        // Проверка существования пользователя
        val owner = listeners.required(input.listenerId)

        // Проверка существования эпизода
        val recording = episodes.required(input.episodeId)

        return (
                current ?: Rating(
                    owner,
                    recording,
                    input.score
                )
                ).apply {

                listener = owner
                episode = recording
                score = input.score
            }
    }
}