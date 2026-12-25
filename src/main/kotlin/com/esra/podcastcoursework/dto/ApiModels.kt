package com.esra.podcastcoursework.dto

data class PodcastInput(val title: String, val description: String)
data class EpisodeInput(val title: String, val audioUrl: String, val podcastId: Long)
data class ListenerInput(val email: String, val name: String, val password: String)
data class SubscriptionInput(val listenerId: Long, val podcastId: Long)
data class RatingInput(val listenerId: Long, val episodeId: Long, val score: Int)

data class PodcastView(val id: Long, val title: String, val description: String)
data class EpisodeView(val id: Long, val title: String, val audioUrl: String, val podcastId: Long)
data class ListenerView(val id: Long, val email: String, val name: String)
data class SubscriptionView(val id: Long, val listenerId: Long, val podcastId: Long)
data class RatingView(val id: Long, val listenerId: Long, val episodeId: Long, val score: Int)
data class LoginRequest(val email: String, val password: String)
