
package com.smartia.usuario.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;
import java.util.Locale;

@Configuration
public class SecurityConfig {

    // ==========================================
    // 1. CODIFICACION DE CONTRASEÑAS
    // ==========================================

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ==========================================
    // 2. AUTENTICACION DESDE MARIADB
    // ==========================================

    @Bean
    public UserDetailsService userDetailsService(
            JdbcTemplate jdbc) {

        return correo -> {

            List<UserDetails> usuarios = jdbc.query("""
                SELECT correo, hash_password, rol
                FROM usuarios
                WHERE correo = ?
                  AND activo = TRUE
                """,
                (rs, fila) -> User.builder()
                    .username(rs.getString("correo"))
                    .password(rs.getString("hash_password"))
                    .authorities(
                        "ROLE_" + rs.getString("rol")
                            .toUpperCase(Locale.ROOT)
                    )
                    .build(),
                correo
            );

            if (usuarios.isEmpty()) {
                throw new UsernameNotFoundException(
                    "Usuario no encontrado o inactivo"
                );
            }

            return usuarios.get(0);
        };
    }

    // ==========================================
    // 3. CONFIGURACION DE SPRING SECURITY
    // ==========================================

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http

            // CORS: usar configuracion de CorsConfig
            .cors(Customizer.withDefaults())

            // Solo para desarrollo con HTTP Basic
            .csrf(csrf -> csrf.disable())

            // API sin sesiones HTTP
            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            // ======================================
            // PERMISOS DE LOS ENDPOINTS
            // ======================================

            .authorizeHttpRequests(auth -> auth

                // ==================================
                // CATALOGOS EDUCATIVOS PUBLICOS
                // ==================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/areas",
                    "/api/actividades",
                    "/api/concursos"
                ).permitAll()

                // ==================================
                // PREGUNTAS PUBLICAS DE MATEMATICAS
                // ==================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/actividades/*/preguntas"
                ).permitAll()

                // ==================================
                // PERFIL DEL USUARIO
                // ==================================

                .requestMatchers(HttpMethod.POST, "/api/usuarios/registro").permitAll()
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/usuarios/me"
                ).authenticated()

                // ==================================
                // HU-09: DIAGNOSTICO ACADEMICO
                // ==================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/estudiantes/*/diagnostico"
                ).hasRole("ESTUDIANTE")

                // ==================================
                // HU-01 Y HU-02: ACTIVIDADES
                // ==================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/actividades/*/activo"
                ).hasRole("ESTUDIANTE")

                .requestMatchers(
                    "/api/actividades/intentos",
                    "/api/actividades/intentos/**"
                ).hasRole("ESTUDIANTE")

                // ==================================
                // HU-04: CONCURSOS Y RANKING
                // ==================================

                .requestMatchers(
                    "/api/intentos",
                    "/api/intentos/**"
                ).hasRole("ESTUDIANTE")

                // ==================================
                // KAIROS: TUTOR CON GEMINI
                // ==================================

                // Solo estudiantes autenticados
                // pueden enviar preguntas al tutor.
                .requestMatchers("/api/kairos", "/api/kairos/**").hasRole("ESTUDIANTE")

                // ==================================
                // ORGANIZACION ESCOLAR Y ADMINISTRACION
                // ==================================
                .requestMatchers("/api/admin", "/api/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,
                    "/api/escuela/mis-solicitudes",
                    "/api/escuela/mis-secciones").hasRole("ESTUDIANTE")
                .requestMatchers(HttpMethod.POST,
                    "/api/escuela/solicitudes").hasRole("ESTUDIANTE")
                .requestMatchers("/api/escuela/docente", "/api/escuela/docente/**").hasRole("DOCENTE")

                // ==================================
                // EVALUACIONES OFICIALES DEL DOCENTE
                // ==================================
                .requestMatchers(HttpMethod.GET, "/api/evaluaciones/imagenes/**").hasAnyRole("DOCENTE", "ESTUDIANTE")
                .requestMatchers("/api/evaluaciones/docente", "/api/evaluaciones/docente/**").hasRole("DOCENTE")
                .requestMatchers("/api/evaluaciones/estudiante", "/api/evaluaciones/estudiante/**").hasRole("ESTUDIANTE")

                // ==================================
                // HU-08: SEGUIMIENTO DOCENTE
                // ==================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/docentes/**"
                ).hasRole("DOCENTE")

                // ==================================
                // BLOQUEAR RUTAS NO AUTORIZADAS
                // ==================================

                .requestMatchers(
                    "/api/docentes/**",
                    "/api/estudiantes/**"
                ).denyAll()

                // Denegar rutas no declaradas
                .anyRequest().denyAll()
            )

            // HTTP Basic para pruebas locales
            .httpBasic(Customizer.withDefaults());

        return http.build();
    }
}
