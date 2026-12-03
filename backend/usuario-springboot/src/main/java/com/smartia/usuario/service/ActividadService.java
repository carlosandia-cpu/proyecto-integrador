
package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ActividadService {

    private final JdbcTemplate jdbc;

    public ActividadService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ==========================================
    // 1. OBJETOS DE RESPUESTA (DTO)
    // ==========================================

    public record OpcionDTO(
        Long idOpcion,
        String texto
    ) {}

    public record PreguntaDTO(
        Long idPregunta,
        String enunciado,
        int puntos,
        List<OpcionDTO> opciones
    ) {}

    public record InicioDTO(
        Long idIntentoActividad,
        Long idEstudiante,
        Long idActividad,
        String estado
    ) {}

    public record ResultadoDTO(
        Long idIntentoActividad,
        String estado,
        BigDecimal puntaje,
        int correctas,
        int incorrectas,
        int sinResponder,
        int totalPreguntas,
        int porcentajeAciertos,
        Boolean aprobado
    ) {}

    public record EstadoDTO(
        Long idIntentoActividad,
        String estado,
        boolean lectura,
        boolean lecturaFinalizada,
        int segundosRestantes,
        Map<Long, Long> respuestasGuardadas
    ) {}

    private record IntentoInfo(
        Long idActividad,
        String estado
    ) {}

    // ==========================================
    // 2. VERIFICAR ACTIVIDAD PUBLICADA
    // ==========================================

    private void verificarActividad(Long id) {

        Integer existe = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM actividades
            WHERE id_actividad = ?
              AND publicada = TRUE
            """,
            Integer.class,
            id
        );

        if (existe == null || existe == 0) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Actividad no disponible"
            );
        }
    }

    // ==========================================
    // 3. IDENTIFICAR COMPRENSION LECTORA
    // ==========================================

    public boolean esLectura(Long actividadId) {

        verificarActividad(actividadId);

        Boolean lectura = jdbc.queryForObject("""
            SELECT (
                contenido_lectura IS NOT NULL
                AND TRIM(contenido_lectura) <> ''
            )
            FROM actividades
            WHERE id_actividad = ?
            """,
            Boolean.class,
            actividadId
        );

        return Boolean.TRUE.equals(lectura);
    }

    // ==========================================
    // 4. CONSULTAR UN INTENTO
    // ==========================================

    private IntentoInfo buscarIntento(
        Long id,
        boolean bloquear
    ) {

        String sql = """
            SELECT id_actividad, estado
            FROM intentos_actividad
            WHERE id_intento_actividad = ?
            """ + (bloquear ? " FOR UPDATE" : "");

        List<IntentoInfo> datos = jdbc.query(
            sql,
            (rs, fila) -> new IntentoInfo(
                rs.getLong("id_actividad"),
                rs.getString("estado")
            ),
            id
        );

        if (datos.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Intento no encontrado"
            );
        }

        return datos.get(0);
    }

    // ==========================================
    // 5. FINALIZAR LECTURA AL AGOTARSE EL TIEMPO
    // ==========================================

    private void cerrarLecturaVencida(Long intentoId) {

        jdbc.update("""
            UPDATE intentos_actividad i
            JOIN actividades a
              ON a.id_actividad = i.id_actividad
            SET i.lectura_finalizada_en =
                DATE_ADD(
                    i.inicio_en,
                    INTERVAL 300 SECOND
                )
            WHERE i.id_intento_actividad = ?
              AND i.estado = 'EN_CURSO'
              AND i.lectura_finalizada_en IS NULL
              AND a.contenido_lectura IS NOT NULL
              AND TRIM(a.contenido_lectura) <> ''
              AND NOW() >= DATE_ADD(
                  i.inicio_en,
                  INTERVAL 300 SECOND
              )
            """,
            intentoId
        );
    }

    // ==========================================
    // 6. RECUPERAR INTENTO ACTIVO
    // ==========================================

    public Long intentoActivo(
        Long estudianteId,
        Long actividadId
    ) {

        verificarActividad(actividadId);

        List<Long> datos = jdbc.query("""
            SELECT id_intento_actividad
            FROM intentos_actividad
            WHERE id_estudiante = ?
              AND id_actividad = ?
              AND estado = 'EN_CURSO'
            ORDER BY id_intento_actividad DESC
            LIMIT 1
            """,
            (rs, fila) -> rs.getLong(1),
            estudianteId,
            actividadId
        );

        return datos.isEmpty()
            ? null
            : datos.get(0);
    }

    // ==========================================
    // 7. ESTADO DEL INTENTO
    // ==========================================

    @Transactional
    public EstadoDTO estado(Long intentoId) {

        IntentoInfo intento = buscarIntento(
            intentoId,
            false
        );

        boolean lectura = esLectura(
            intento.idActividad()
        );

        if (lectura) {
            cerrarLecturaVencida(intentoId);
        }

        Integer restantes = jdbc.queryForObject("""
            SELECT CASE
                WHEN lectura_finalizada_en IS NOT NULL
                THEN 0
                ELSE GREATEST(
                    0,
                    300 - TIMESTAMPDIFF(
                        SECOND,
                        inicio_en,
                        NOW()
                    )
                )
            END
            FROM intentos_actividad
            WHERE id_intento_actividad = ?
            """,
            Integer.class,
            intentoId
        );

        Boolean finalizada = jdbc.queryForObject("""
            SELECT lectura_finalizada_en IS NOT NULL
            FROM intentos_actividad
            WHERE id_intento_actividad = ?
            """,
            Boolean.class,
            intentoId
        );

        Map<Long, Long> respuestas = new HashMap<>();

        jdbc.query("""
            SELECT id_pregunta, id_opcion
            FROM respuestas_actividad
            WHERE id_intento_actividad = ?
            """,
            (org.springframework.jdbc.core.RowCallbackHandler)
                rs -> respuestas.put(
                    rs.getLong("id_pregunta"),
                    rs.getLong("id_opcion")
                ),
            intentoId
        );

        return new EstadoDTO(
            intentoId,
            intento.estado(),
            lectura,
            !lectura || Boolean.TRUE.equals(finalizada),
            lectura
                ? (restantes == null ? 0 : restantes)
                : 0,
            respuestas
        );
    }

    // ==========================================
    // 8. TERMINAR LECTURA VOLUNTARIAMENTE
    // ==========================================

    @Transactional
    public EstadoDTO finalizarLectura(Long intentoId) {

        IntentoInfo intento = buscarIntento(
            intentoId,
            true
        );

        if (!"EN_CURSO".equals(intento.estado())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La actividad ya finalizo"
            );
        }

        if (!esLectura(intento.idActividad())) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Esta actividad no requiere lectura"
            );
        }

        // Una vez registrada la finalizacion
        // no puede volver a la etapa de lectura.
        jdbc.update("""
            UPDATE intentos_actividad
            SET lectura_finalizada_en = CASE
                WHEN NOW() >= DATE_ADD(
                    inicio_en,
                    INTERVAL 300 SECOND
                )
                THEN DATE_ADD(
                    inicio_en,
                    INTERVAL 300 SECOND
                )
                ELSE NOW()
            END
            WHERE id_intento_actividad = ?
              AND lectura_finalizada_en IS NULL
            """,
            intentoId
        );

        return estado(intentoId);
    }

    // ==========================================
    // 9. PROTEGER ETAPA DE LECTURA
    // ==========================================

    private void exigirLecturaFinalizada(
        Long intentoId,
        Long actividadId
    ) {

        if (!esLectura(actividadId)) {
            return;
        }

        cerrarLecturaVencida(intentoId);

        Boolean finalizada = jdbc.queryForObject("""
            SELECT lectura_finalizada_en IS NOT NULL
            FROM intentos_actividad
            WHERE id_intento_actividad = ?
            """,
            Boolean.class,
            intentoId
        );

        if (!Boolean.TRUE.equals(finalizada)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Primero debes finalizar la lectura"
            );
        }
    }

    // ==========================================
    // 10. PREGUNTAS PUBLICAS DE MATEMATICAS
    // ==========================================

    public List<PreguntaDTO> preguntas(Long actividadId) {

        verificarActividad(actividadId);

        if (esLectura(actividadId)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Las preguntas de lectura requieren un intento"
            );
        }

        return consultarPreguntas(actividadId);
    }

    // ==========================================
    // 11. PREGUNTAS DEL INTENTO
    // ==========================================

    @Transactional
    public List<PreguntaDTO> preguntasIntento(
        Long intentoId
    ) {

        IntentoInfo intento = buscarIntento(
            intentoId,
            false
        );

        if (!"EN_CURSO".equals(intento.estado())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Actividad finalizada"
            );
        }

        exigirLecturaFinalizada(
            intentoId,
            intento.idActividad()
        );

        return consultarPreguntas(
            intento.idActividad()
        );
    }

    // ==========================================
    // 12. CONSULTAR PREGUNTAS Y OPCIONES
    // ==========================================

    private List<PreguntaDTO> consultarPreguntas(
        Long actividadId
    ) {

        return jdbc.query("""
            SELECT
                id_pregunta,
                enunciado,
                puntos
            FROM preguntas
            WHERE id_actividad = ?
              AND activa = TRUE
            ORDER BY id_pregunta
            """,
            (rs, fila) -> {

                long idPregunta = rs.getLong(
                    "id_pregunta"
                );

                List<OpcionDTO> opciones = jdbc.query("""
                    SELECT id_opcion, texto
                    FROM opciones
                    WHERE id_pregunta = ?
                    ORDER BY orden
                    """,
                    (op, indice) -> new OpcionDTO(
                        op.getLong("id_opcion"),
                        op.getString("texto")
                    ),
                    idPregunta
                );

                return new PreguntaDTO(
                    idPregunta,
                    rs.getString("enunciado"),
                    rs.getInt("puntos"),
                    opciones
                );
            },
            actividadId
        );
    }

    // ==========================================
    // 13. INICIAR UNA ACTIVIDAD
    // ==========================================

    @Transactional
    public InicioDTO iniciar(
        Long estudianteId,
        Long actividadId
    ) {

        // Bloquear el registro del estudiante
        // durante la creacion del intento.
        List<Long> estudiantes = jdbc.query("""
            SELECT id_estudiante
            FROM estudiantes
            WHERE id_estudiante = ?
            FOR UPDATE
            """,
            (rs, fila) -> rs.getLong(1),
            estudianteId
        );

        if (estudiantes.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Estudiante no encontrado"
            );
        }

        verificarActividad(actividadId);

        Integer cantidadPreguntas = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM preguntas
            WHERE id_actividad = ?
              AND activa = TRUE
            """,
            Integer.class,
            actividadId
        );

        if (
            cantidadPreguntas == null ||
            cantidadPreguntas == 0
        ) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La actividad no tiene preguntas"
            );
        }

        Integer activos = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM intentos_actividad
            WHERE id_estudiante = ?
              AND id_actividad = ?
              AND estado = 'EN_CURSO'
            """,
            Integer.class,
            estudianteId,
            actividadId
        );

        if (activos != null && activos > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Ya tienes esta actividad en curso"
            );
        }

        GeneratedKeyHolder key = new GeneratedKeyHolder();

        jdbc.update(connection -> {

            var ps = connection.prepareStatement("""
                INSERT INTO intentos_actividad
                    (
                        id_estudiante,
                        id_actividad,
                        estado
                    )
                VALUES (?, ?, 'EN_CURSO')
                """,
                Statement.RETURN_GENERATED_KEYS
            );

            ps.setLong(1, estudianteId);
            ps.setLong(2, actividadId);

            return ps;
        }, key);

        if (key.getKey() == null) {
            throw new IllegalStateException(
                "No se pudo obtener el ID del intento"
            );
        }

        return new InicioDTO(
            key.getKey().longValue(),
            estudianteId,
            actividadId,
            "EN_CURSO"
        );
    }

    // ==========================================
    // 14. RUTA LEGADA DE RESPUESTAS
    // ==========================================

    // El controlador nuevo debe utilizar
    // ControlPreguntaService para las respuestas
    // temporizadas. Este metodo se conserva por
    // compatibilidad interna, pero no puede
    // modificar preguntas controladas.

    @Transactional
    public void responder(
        Long intentoId,
        Long preguntaId,
        Long opcionId
    ) {

        IntentoInfo intento = buscarIntento(
            intentoId,
            true
        );

        if (!"EN_CURSO".equals(intento.estado())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La actividad ya finalizo"
            );
        }

        Integer controles = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM control_preguntas_actividad
            WHERE id_intento_actividad = ?
            """,
            Integer.class,
            intentoId
        );

        if (controles != null && controles > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Utiliza el control temporizado"
            );
        }

        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Las respuestas deben enviarse mediante el control temporizado"
        );
    }

    // ==========================================
    // 15. ACTUALIZAR PREGUNTAS VENCIDAS
    // ==========================================

    private void actualizarPreguntasVencidas(
        Long intentoId
    ) {

        jdbc.update("""
            UPDATE control_preguntas_actividad
            SET estado = 'VENCIDA',
                fin_en = DATE_ADD(
                    inicio_en,
                    INTERVAL duracion_segundos SECOND
                )
            WHERE id_intento_actividad = ?
              AND estado = 'ACTIVA'
              AND NOW(3) >= DATE_ADD(
                  inicio_en,
                  INTERVAL duracion_segundos SECOND
              )
            """,
            intentoId
        );
    }

    // ==========================================
    // 16. COMPROBAR PREGUNTAS PENDIENTES
    // ==========================================

    private void exigirPreguntasCompletadas(
        Long intentoId,
        Long actividadId
    ) {

        Integer pendientes = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM preguntas p

            LEFT JOIN control_preguntas_actividad c
              ON c.id_pregunta = p.id_pregunta
             AND c.id_intento_actividad = ?

            WHERE p.id_actividad = ?
              AND p.activa = TRUE
              AND (
                  c.id_control IS NULL
                  OR c.estado = 'ACTIVA'
              )
            """,
            Integer.class,
            intentoId,
            actividadId
        );

        if (pendientes != null && pendientes > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Todavia hay preguntas pendientes"
            );
        }
    }

    // ==========================================
    // 17. FINALIZAR Y CALIFICAR ACTIVIDAD
    // ==========================================

    @Transactional
    public ResultadoDTO finalizar(Long intentoId) {

        IntentoInfo intento = buscarIntento(
            intentoId,
            true
        );

        if (!"EN_CURSO".equals(intento.estado())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La actividad ya fue finalizada"
            );
        }

        exigirLecturaFinalizada(
            intentoId,
            intento.idActividad()
        );

        // Marcar vencidas antes de calificar.
        actualizarPreguntasVencidas(intentoId);

        // No finalizar si existe alguna pregunta
        // sin iniciar o que sigue activa.
        exigirPreguntasCompletadas(
            intentoId,
            intento.idActividad()
        );

        ResultadoDTO resultado = calcular(intentoId);

        jdbc.update("""
            UPDATE intentos_actividad
            SET estado = 'FINALIZADO',
                fin_en = NOW(),
                puntaje_obtenido = ?
            WHERE id_intento_actividad = ?
            """,
            resultado.puntaje(),
            intentoId
        );

        return resultado;
    }

    // ==========================================
    // 18. CONSULTAR RESULTADO FINAL
    // ==========================================

    public ResultadoDTO resultado(Long intentoId) {

        IntentoInfo intento = buscarIntento(
            intentoId,
            false
        );

        if (!"FINALIZADO".equals(intento.estado())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La actividad todavia no ha finalizado"
            );
        }

        return calcular(intentoId);
    }

    // ==========================================
    // 19. CALCULAR NOTA Y PENALIZACIONES
    // ==========================================

    private ResultadoDTO calcular(Long intentoId) {

        boolean lectura = Boolean.TRUE.equals(
            jdbc.queryForObject("""
                SELECT (
                    a.contenido_lectura IS NOT NULL
                    AND TRIM(a.contenido_lectura) <> ''
                )
                FROM intentos_actividad i
                JOIN actividades a
                  ON a.id_actividad = i.id_actividad
                WHERE i.id_intento_actividad = ?
                """,
                Boolean.class,
                intentoId
            )
        );

        return jdbc.queryForObject("""
            SELECT

                -- Puntos solo de respuestas correctas
                -- que NO hayan sido penalizadas.
                COALESCE(SUM(
                    CASE
                        WHEN (
                            c.id_control IS NULL
                            OR c.estado = 'RESPONDIDA'
                        )
                        AND o.es_correcta = 1
                        THEN p.puntos
                        ELSE 0
                    END
                ), 0) AS puntaje,

                -- Cantidad de preguntas correctas.
                COALESCE(SUM(
                    CASE
                        WHEN (
                            c.id_control IS NULL
                            OR c.estado = 'RESPONDIDA'
                        )
                        AND o.es_correcta = 1
                        THEN 1
                        ELSE 0
                    END
                ), 0) AS correctas,

                -- Preguntas respondidas incorrectamente.
                COALESCE(SUM(
                    CASE
                        WHEN r.id_respuesta_actividad IS NOT NULL
                         AND (
                             c.id_control IS NULL
                             OR c.estado = 'RESPONDIDA'
                         )
                         AND o.es_correcta = 0
                        THEN 1
                        ELSE 0
                    END
                ), 0) AS incorrectas,

                -- Sin responder o con penalizacion.
                COALESCE(SUM(
                    CASE
                        WHEN c.estado IN (
                            'VENCIDA',
                            'PENALIZADA'
                        )
                        OR r.id_respuesta_actividad IS NULL
                        THEN 1
                        ELSE 0
                    END
                ), 0) AS sin_responder,

                COUNT(*) AS total

            FROM intentos_actividad i

            JOIN preguntas p
              ON p.id_actividad = i.id_actividad
             AND p.activa = TRUE

            LEFT JOIN respuestas_actividad r
              ON r.id_intento_actividad =
                 i.id_intento_actividad
             AND r.id_pregunta = p.id_pregunta

            LEFT JOIN opciones o
              ON o.id_opcion = r.id_opcion

            LEFT JOIN control_preguntas_actividad c
              ON c.id_intento_actividad =
                 i.id_intento_actividad
             AND c.id_pregunta = p.id_pregunta

            WHERE i.id_intento_actividad = ?
            """,
            (rs, fila) -> {

                int correctas = rs.getInt("correctas");
                int total = rs.getInt("total");

                int porcentaje = total == 0
                    ? 0
                    : (int) Math.round(
                        correctas * 100.0 / total
                    );

                // Solo Comprension lectora aplica
                // la condicion de aprobar con 70%.
                Boolean aprobado = lectura
                    ? total > 0
                      && correctas * 100 >= total * 70
                    : null;

                return new ResultadoDTO(
                    intentoId,
                    "FINALIZADO",
                    rs.getBigDecimal("puntaje"),
                    correctas,
                    rs.getInt("incorrectas"),
                    rs.getInt("sin_responder"),
                    total,
                    porcentaje,
                    aprobado
                );
            },
            intentoId
        );
    }
}
