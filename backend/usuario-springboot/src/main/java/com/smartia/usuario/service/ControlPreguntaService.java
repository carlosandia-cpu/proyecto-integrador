
package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ControlPreguntaService {

    private final JdbcTemplate jdbc;

    public ControlPreguntaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record PreguntaEstado(
        Long idPregunta,
        String estado,
        int segundosRestantes
    ) {}

    public record ControlDTO(
        Long idIntentoActividad,
        Long preguntaActual,
        List<PreguntaEstado> preguntas
    ) {}

    private record Intento(
        Long idActividad,
        String estado,
        boolean lectura,
        boolean lecturaFinalizada
    ) {}

    private Intento obtenerIntento(Long id, boolean bloquear) {
        String sql = """
            SELECT
                i.id_actividad,
                i.estado,
                (
                    a.contenido_lectura IS NOT NULL
                    AND TRIM(a.contenido_lectura) <> ''
                ) AS lectura,
                (
                    i.lectura_finalizada_en IS NOT NULL
                    OR NOW() >= DATE_ADD(
                        i.inicio_en, INTERVAL 300 SECOND
                    )
                ) AS lectura_finalizada
            FROM intentos_actividad i
            JOIN actividades a
              ON a.id_actividad = i.id_actividad
            WHERE i.id_intento_actividad = ?
            """ + (bloquear ? " FOR UPDATE" : "");

        List<Intento> datos = jdbc.query(
            sql,
            (rs, fila) -> new Intento(
                rs.getLong("id_actividad"),
                rs.getString("estado"),
                rs.getBoolean("lectura"),
                rs.getBoolean("lectura_finalizada")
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

    private void exigirEnCurso(Intento intento) {
        if (!"EN_CURSO".equals(intento.estado())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La actividad ya fue finalizada"
            );
        }

        if (intento.lectura() &&
            !intento.lecturaFinalizada()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Primero finaliza la lectura"
            );
        }
    }

    // Las practicas son libres: ninguna pregunta vence por tiempo.
    private void actualizarVencidas(Long intentoId) {
        // Los controles antiguos se conservan para auditoria.
    }

    private List<PreguntaEstado> estados(Long intentoId) {
        return jdbc.query("""
            SELECT
                id_pregunta,
                estado,
                CASE
                    WHEN estado <> 'ACTIVA' THEN 0
                    ELSE 2147483647
                END AS restantes
            FROM control_preguntas_actividad
            WHERE id_intento_actividad = ?
            ORDER BY id_control
            """,
            (rs, fila) -> new PreguntaEstado(
                rs.getLong("id_pregunta"),
                rs.getString("estado"),
                rs.getInt("restantes")
            ),
            intentoId
        );
    }

    private ControlDTO construirEstado(Long intentoId) {
        List<PreguntaEstado> lista = estados(intentoId);

        Long actual = lista.stream()
            .filter(p -> "ACTIVA".equals(p.estado()))
            .map(PreguntaEstado::idPregunta)
            .findFirst()
            .orElse(null);

        return new ControlDTO(intentoId, actual, lista);
    }

    // ===========================================
    // CONSULTAR EL ESTADO REAL DEL CUESTIONARIO
    // ===========================================

    @Transactional
    public ControlDTO estado(Long intentoId) {
        Intento intento = obtenerIntento(intentoId, true);
        exigirEnCurso(intento);

        actualizarVencidas(intentoId);
        return construirEstado(intentoId);
    }

    // ===========================================
    // INICIAR LA SIGUIENTE PREGUNTA
    // ===========================================

    @Transactional
    public ControlDTO iniciarSiguiente(Long intentoId) {
        Intento intento = obtenerIntento(intentoId, true);
        exigirEnCurso(intento);

        actualizarVencidas(intentoId);

        ControlDTO actual = construirEstado(intentoId);

        if (actual.preguntaActual() != null) {
            return actual;
        }

        List<Long> pendientes = jdbc.query("""
            SELECT p.id_pregunta
            FROM preguntas p
            LEFT JOIN control_preguntas_actividad c
              ON c.id_pregunta = p.id_pregunta
             AND c.id_intento_actividad = ?
            WHERE p.id_actividad = ?
              AND p.activa = TRUE
              AND c.id_control IS NULL
            ORDER BY p.id_pregunta
            LIMIT 1
            """,
            (rs, fila) -> rs.getLong(1),
            intentoId,
            intento.idActividad()
        );

        if (pendientes.isEmpty()) {
            return construirEstado(intentoId);
        }

        Long idPregunta = pendientes.get(0);

        int duracion = 2147483647; // No existe limite por pregunta en practicas

        jdbc.update("""
            INSERT INTO control_preguntas_actividad
                (
                    id_intento_actividad,
                    id_pregunta,
                    duracion_segundos,
                    estado
                )
            VALUES (?, ?, ?, 'ACTIVA')
            """,
            intentoId,
            idPregunta,
            duracion
        );

        return construirEstado(intentoId);
    }

    // ===========================================
    // RESPONDER PREGUNTA ACTIVA
    // ===========================================

    @Transactional
    public ControlDTO responder(
        Long intentoId,
        Long preguntaId,
        Long opcionId
    ) {
        Intento intento = obtenerIntento(intentoId, true);
        exigirEnCurso(intento);

        actualizarVencidas(intentoId);

        List<String> estados = jdbc.query("""
            SELECT estado
            FROM control_preguntas_actividad
            WHERE id_intento_actividad = ?
              AND id_pregunta = ?
            FOR UPDATE
            """,
            (rs, fila) -> rs.getString(1),
            intentoId,
            preguntaId
        );

        if (estados.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La pregunta todavía no está habilitada"
            );
        }

        // Si ya venció o fue penalizada, no vale puntos.
        if (!"ACTIVA".equals(estados.get(0))) {
            return construirEstado(intentoId);
        }

        Integer opcionValida = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM preguntas p
            JOIN opciones o
              ON o.id_pregunta = p.id_pregunta
            WHERE p.id_pregunta = ?
              AND p.id_actividad = ?
              AND p.activa = TRUE
              AND o.id_opcion = ?
            """,
            Integer.class,
            preguntaId,
            intento.idActividad(),
            opcionId
        );

        if (opcionValida == null || opcionValida == 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Opción no válida"
            );
        }

        jdbc.update("""
            INSERT INTO respuestas_actividad
                (
                    id_intento_actividad,
                    id_pregunta,
                    id_opcion
                )
            VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE
                id_opcion = VALUES(id_opcion),
                respondida_en = CURRENT_TIMESTAMP
            """,
            intentoId,
            preguntaId,
            opcionId
        );

        jdbc.update("""
            UPDATE control_preguntas_actividad
            SET estado = 'RESPONDIDA',
                fin_en = NOW(3)
            WHERE id_intento_actividad = ?
              AND id_pregunta = ?
              AND estado = 'ACTIVA'
            """,
            intentoId,
            preguntaId
        );

        return construirEstado(intentoId);
    }

    // ===========================================
    // PENALIZAR SOLO UNA PREGUNTA
    // ===========================================

    // Cambiar de pestana durante una practica nunca penaliza.
    @Transactional
    public ControlDTO penalizar(Long intentoId, Long preguntaId) {
        return estado(intentoId);
    }
}
