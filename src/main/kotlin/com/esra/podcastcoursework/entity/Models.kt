package com.esra.podcastcoursework.entity

import jakarta.persistence.*

@MappedSuperclass
abstract class Record {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0
}

@Entity
@Table(name = "podcasts")
class Podcast(var title: String, var description: String) : Record()

@Entity
@Table(name = "episodes")
class Episode(
    var title: String,
    var audioUrl: String,
    @ManyToOne(optional = false) var podcast: Podcast
) : Record()

@Entity
@Table(name = "listeners")
class Listener(
    @Column(unique = true, nullable = false) var email: String,
    var name: String,
    var passwordHash: String,
    var admin: Boolean = false
) : Record()

@Entity
@Table(name = "subscriptions", uniqueConstraints = [UniqueConstraint(columnNames = ["listener_id", "podcast_id"])])
class Subscription(
    @ManyToOne(optional = false) @JoinColumn(name = "listener_id") var listener: Listener,
    @ManyToOne(optional = false) @JoinColumn(name = "podcast_id") var podcast: Podcast
) : Record()

@Entity
@Table(name = "ratings", uniqueConstraints = [UniqueConstraint(columnNames = ["listener_id", "episode_id"])])
class Rating(
    @ManyToOne(optional = false) @JoinColumn(name = "listener_id") var listener: Listener,
    @ManyToOne(optional = false) @JoinColumn(name = "episode_id") var episode: Episode,
    var score: Int
) : Record()
