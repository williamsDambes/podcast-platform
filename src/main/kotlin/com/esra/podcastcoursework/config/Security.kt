package com.esra.podcastcoursework.config

import com.esra.podcastcoursework.dto.LoginRequest
import com.esra.podcastcoursework.repository.ListenerRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.core.AuthenticationException
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.security.web.csrf.CsrfFilter
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.web.bind.annotation.*
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.server.ResponseStatusException
import java.util.Locale

// ==========================================
// Данные авторизованного пользователя
// ==========================================

class SessionUser(
    val listenerId: Long,
    email: String,
    passwordHash: String,
    val admin: Boolean
) : User(
    email,
    passwordHash,
    listOf(
        SimpleGrantedAuthority(
            if (admin) "ROLE_ADMIN" else "ROLE_LISTENER"
        )
    )
)

// ==========================================
// Проверка действительности сессии
// ==========================================

class SessionValidationFilter(
    private val listeners: ListenerRepository
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {

        val authentication =
            SecurityContextHolder.getContext().authentication

        if (authentication != null &&
            authentication.isAuthenticated
        ) {

            val user = authentication.principal as? SessionUser

            if (user == null) {
                invalidateSession(request, response)
                return
            }

            // Проверка существования пользователя
            val listener = listeners
                .findById(user.listenerId)
                .orElse(null)

            // Проверка актуальности данных пользователя
            if (
                listener == null ||
                listener.email != user.username ||
                listener.admin != user.admin
            ) {

                invalidateSession(request, response)
                return
            }
        }

        filterChain.doFilter(request, response)
    }

    // Завершение недействительной сессии
    private fun invalidateSession(
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {

        SecurityContextHolder.clearContext()

        request.getSession(false)?.invalidate()

        response.status =
            HttpServletResponse.SC_UNAUTHORIZED
    }
}

// ==========================================
// Конфигурация безопасности
// ==========================================

@Configuration
class Security {

    // Хеширование паролей
    @Bean
    fun passwordEncoder() =
        BCryptPasswordEncoder()

    // Загрузка пользователя из базы данных
    @Bean
    fun userDetails(
        listeners: ListenerRepository
    ) = UserDetailsService { email ->

        val listener = listeners.findByEmail(
            email.trim().lowercase(Locale.ROOT)
        ) ?: throw UsernameNotFoundException(
            "Invalid credentials"
        )

        SessionUser(
            listenerId = listener.id,
            email = listener.email,
            passwordHash = listener.passwordHash,
            admin = listener.admin
        )
    }

    // Менеджер аутентификации
    @Bean
    fun authenticationManager(
        configuration: AuthenticationConfiguration
    ): AuthenticationManager =
        configuration.authenticationManager

    // Хранение контекста безопасности
    @Bean
    fun contextRepository() =
        HttpSessionSecurityContextRepository()

    // Настройка правил доступа
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        context: HttpSessionSecurityContextRepository,
        listeners: ListenerRepository
    ): SecurityFilterChain {

        return http

            // Защита от CSRF
            .csrf {
                it.ignoringRequestMatchers(
                    "/api/auth/login"
                )
            }

            // Хранение сессии пользователя
            .securityContext {
                it.securityContextRepository(context)
            }

            // Проверка действительности сессии
            .addFilterBefore(
                SessionValidationFilter(listeners),
                CsrfFilter::class.java
            )

            // Разграничение прав доступа
            .authorizeHttpRequests {

                it.requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/login"
                ).permitAll()

                    .requestMatchers(
                        "/api/csrf"
                    ).permitAll()

                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/podcasts",
                        "/api/podcasts/**",
                        "/api/episodes",
                        "/api/episodes/**"
                    ).authenticated()

                    .requestMatchers(
                        "/api/**"
                    ).hasRole("ADMIN")

                    .anyRequest().denyAll()
            }

            // Обработка ошибок авторизации
            .exceptionHandling {

                it.authenticationEntryPoint {
                        _, response, _ ->

                    response.status =
                        HttpServletResponse.SC_UNAUTHORIZED
                }
            }

            // Выход из системы
            .logout {

                it.logoutUrl("/api/auth/logout")

                    .invalidateHttpSession(true)

                    .clearAuthentication(true)

                    .deleteCookies("JSESSIONID")

                    .logoutSuccessHandler {
                            _, response, _ ->

                        response.status =
                            HttpServletResponse.SC_NO_CONTENT
                    }
            }

            .build()
    }
}

// ==========================================
// Контроллер аутентификации
// ==========================================

@RestController
class AuthController(
    private val manager: AuthenticationManager,
    private val contexts: HttpSessionSecurityContextRepository
) {

    // Получение CSRF-токена
    @GetMapping("/api/csrf")
    fun csrf(token: CsrfToken) =
        mapOf(
            "headerName" to token.headerName,
            "token" to token.token
        )

    // Вход пользователя в систему
    @PostMapping("/api/auth/login")
    fun login(
        @RequestBody input: LoginRequest,
        request: HttpServletRequest,
        response: HttpServletResponse
    ): Map<String, String> {

        val authentication = try {

            manager.authenticate(
                UsernamePasswordAuthenticationToken
                    .unauthenticated(
                        input.email,
                        input.password
                    )
            )

        } catch (_: AuthenticationException) {

            throw ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid credentials"
            )
        }

        // Обновление идентификатора сессии
        ChangeSessionIdAuthenticationStrategy()
            .onAuthentication(
                authentication,
                request,
                response
            )

        // Создание контекста безопасности
        val context =
            SecurityContextHolder.createEmptyContext()

        context.authentication = authentication

        SecurityContextHolder.setContext(context)

        contexts.saveContext(
            context,
            request,
            response
        )

        return mapOf(
            "email" to authentication.name
        )
    }
}