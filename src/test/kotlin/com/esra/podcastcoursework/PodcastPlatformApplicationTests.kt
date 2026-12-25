package com.esra.podcastcoursework

import com.esra.podcastcoursework.dto.PodcastInput
import com.esra.podcastcoursework.entity.Listener
import com.esra.podcastcoursework.entity.Podcast
import com.esra.podcastcoursework.repository.ListenerRepository
import com.esra.podcastcoursework.repository.PodcastRepository
import com.esra.podcastcoursework.service.Podcasts
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.springframework.web.filter.DelegatingFilterProxy
import org.springframework.web.server.ResponseStatusException

@ExtendWith(MockitoExtension::class)
class PodcastServiceTest {
    @Mock lateinit var repository: PodcastRepository

    @Test
    fun `blank title is rejected before database access`() {
        assertThrows(ResponseStatusException::class.java) {
            Podcasts(repository).create(PodcastInput(" ", "Description"))
        }
        verifyNoInteractions(repository)
    }

    @Test
    fun `search maps repository results`() {
        val podcast = Podcast("Kotlin basics", "First steps").apply { id = 5 }
        `when`(repository.findByTitleContainingIgnoreCase("Kotlin")).thenReturn(listOf(podcast))
        assertEquals(5L, Podcasts(repository).search(" Kotlin ").single().id)
    }
}

@SpringBootTest(properties = [
    "spring.datasource.url=jdbc:h2:mem:podcast_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop"
])
class PodcastPlatformApplicationTests {
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var podcasts: PodcastRepository
    @Autowired lateinit var listeners: ListenerRepository
    @Autowired lateinit var encoder: PasswordEncoder
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
            .addFilters<org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder>(
                DelegatingFilterProxy("springSecurityFilterChain", context)
            ).build()
        if (listeners.findByEmail("admin@example.test") == null)
            listeners.save(Listener("admin@example.test", "Test administrator", requireNotNull(encoder.encode("test-password")), true))
        if (listeners.findByEmail("listener@example.test") == null)
            listeners.save(Listener("listener@example.test", "Test listener", requireNotNull(encoder.encode("test-password"))))
    }

    @Test
    fun `repository searches without matching case`() {
        val inserted = podcasts.save(Podcast("Практика Kotlin", "Repository test"))
        assertTrue(podcasts.findByTitleContainingIgnoreCase("kotlin").any { it.id == inserted.id })
    }

    @Test
    fun `protected API rejects anonymous requests and accepts a logged-in session`() {
        mvc.perform(get("/api/podcasts")).andExpect(status().isUnauthorized)
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("""{"email":"admin@example.test","password":"wrong"}"""))
            .andExpect(status().isUnauthorized)
        val session = login("listener")
        mvc.perform(get("/api/podcasts").session(session)).andExpect(status().isOk)
        mvc.perform(get("/api/users").session(session)).andExpect(status().isForbidden)
    }

    @Test
    fun `administrator creates reads updates and deletes a podcast`() {
        val session = login("admin")
        val response = mvc.perform(get("/api/csrf").session(session))
            .andExpect(status().isOk).andReturn().response.contentAsString
        val token = Regex(""""token"\s*:\s*"([^"]+)"""").find(response)!!.groupValues[1]
        fun input(title: String) = """{"title":"$title","description":"Test"}"""
        mvc.perform(post("/api/podcasts").session(session).contentType(MediaType.APPLICATION_JSON)
            .content(input("No token"))).andExpect(status().isForbidden)
        mvc.perform(post("/api/podcasts").session(session).header("X-CSRF-TOKEN", token)
            .contentType(MediaType.APPLICATION_JSON).content(input(" "))).andExpect(status().isBadRequest)
        mvc.perform(post("/api/podcasts").session(session).header("X-CSRF-TOKEN", token)
            .contentType(MediaType.APPLICATION_JSON).content(input("CRUD demo"))).andExpect(status().isCreated)
        val id = podcasts.findByTitleContainingIgnoreCase("CRUD demo").single().id
        mvc.perform(get("/api/podcasts/{id}", id).session(session))
            .andExpect(status().isOk).andExpect(jsonPath("$.title").value("CRUD demo"))
        mvc.perform(put("/api/podcasts/{id}", id).session(session).header("X-CSRF-TOKEN", token)
            .contentType(MediaType.APPLICATION_JSON).content(input("Updated"))).andExpect(status().isOk)
        mvc.perform(delete("/api/podcasts/{id}", id).session(session).header("X-CSRF-TOKEN", token))
            .andExpect(status().isNoContent)
        mvc.perform(get("/api/podcasts/{id}", id).session(session)).andExpect(status().isNotFound)
    }

    private fun login(user: String): MockHttpSession =
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("""{"email":"$user@example.test","password":"test-password"}"""))
            .andExpect(status().isOk).andReturn().request.getSession(false) as MockHttpSession
}
