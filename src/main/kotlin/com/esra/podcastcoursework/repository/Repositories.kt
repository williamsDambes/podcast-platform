package com.esra.podcastcoursework.repository

import com.esra.podcastcoursework.entity.*
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock

// Репозиторий подкастов
interface PodcastRepository : JpaRepository<Podcast, Long> {

    fun findByTitleContainingIgnoreCase(
        title: String
    ): List<Podcast>
}

// Репозиторий эпизодов
interface EpisodeRepository : JpaRepository<Episode, Long> {

    fun findByPodcastId(
        podcastId: Long
    ): List<Episode>
}

// Репозиторий пользователей
interface ListenerRepository : JpaRepository<Listener, Long> {

    fun findByEmail(email: String): Listener?

    // Подсчёт количества администраторов
    fun countByAdminTrue(): Long

    // Блокировка записей администраторов при удалении
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findAllByAdminTrueOrderByIdAsc(): List<Listener>
}

// Репозиторий подписок
interface SubscriptionRepository :
    JpaRepository<Subscription, Long>

// Репозиторий оценок
interface RatingRepository :
    JpaRepository<Rating, Long>