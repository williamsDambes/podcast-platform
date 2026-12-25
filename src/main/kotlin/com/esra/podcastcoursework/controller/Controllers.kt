package com.esra.podcastcoursework.controller

import com.esra.podcastcoursework.dto.*
import com.esra.podcastcoursework.service.*
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.*

abstract class CrudController<I, O>(private val service: Crud<I, O>) {
    @GetMapping
    fun list(): List<O> = service.list()

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): O = service.get(id)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@RequestBody input: I): O = service.create(input)

    @PutMapping("/{id}")
    fun update(@PathVariable id: Long, @RequestBody input: I): O = service.update(id, input)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long) = service.delete(id)
}

@RestController
@RequestMapping("/api/podcasts")
class PodcastController(private val podcasts: Podcasts) : CrudController<PodcastInput, PodcastView>(podcasts) {
    @GetMapping("/search")
    fun search(@RequestParam title: String) = podcasts.search(title)
}

@RestController
@RequestMapping("/api/episodes")
class EpisodeController(private val episodes: Episodes) : CrudController<EpisodeInput, EpisodeView>(episodes) {
    @GetMapping("/by-podcast/{id}")
    fun byPodcast(@PathVariable id: Long) = episodes.byPodcast(id)
}

@RestController
@RequestMapping("/api/users")
class ListenerController(listeners: Listeners) : CrudController<ListenerInput, ListenerView>(listeners)

@RestController
@RequestMapping("/api/subscriptions")
class SubscriptionController(subscriptions: Subscriptions) : CrudController<SubscriptionInput, SubscriptionView>(subscriptions)

@RestController
@RequestMapping("/api/ratings")
class RatingController(ratings: Ratings) : CrudController<RatingInput, RatingView>(ratings)

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(DataIntegrityViolationException::class)
    fun conflict(): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Duplicate record or active references")
}
