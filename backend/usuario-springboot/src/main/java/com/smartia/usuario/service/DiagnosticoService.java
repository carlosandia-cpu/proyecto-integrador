
package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class DiagnosticoService {

    private final JdbcTemplate jdbc;

    public DiagnosticoService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Diagnostico general por materia.
    public record AreaDiagnosticoDTO(
        String area,
        int totalPreguntas,
        int correctas,
        int incorrectas,
        int sinResponder,
        double porcentajeAciertos,
        String diagnostico
    ) {}

    // Diagnostico especifico por tema academico.
    public record TemaDiagnosticoDTO(
        Long idTema,
        String area,
        String tema,
        int totalPreguntas,
        int preguntasDistintas,
        int correctas,
        int incorrectas,
        int sinResponder,
        double porcentajeAciertos,
        String diagnostico
    ) {}

    // Respuesta completa del perfil academico.
    public record DiagnosticoDTO(
        Long idEstudiante,
        List<AreaDiagnosticoDTO> areas,
        List<TemaDiagnosticoDTO> temas
    ) {}

    public DiagnosticoDTO obtenerDiagnostico(Long idEstudiante) {

        Integer existe = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM estudiantes
            WHERE id_estudiante = ?
            """, Integer.class, idEstudiante);

        if (existe == null || existe == 0) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Estudiante no encontrado"
            );
        }

        List<AreaDiagnosticoDTO> areas =
            obtenerDiagnosticoAreas(idEstudiante);

        List<TemaDiagnosticoDTO> temas =
            obtenerDiagnosticoTemas(idEstudiante);

        return new DiagnosticoDTO(
            idEstudiante,
            areas,
            temas
        );
    }

    private List<AreaDiagnosticoDTO> obtenerDiagnosticoAreas(
        Long idEstudiante
    ) {

        String sql = """
            SELECT
                resultados.id_area,
                resultados.area,
                SUM(resultados.total) AS total_preguntas,
                SUM(resultados.correctas) AS correctas,
                SUM(resultados.incorrectas) AS incorrectas,
                SUM(resultados.sin_responder) AS sin_responder

            FROM (

                SELECT
                    a.id_area,
                    a.nombre AS area,
                    COUNT(*) AS total,

                    SUM(CASE
                        WHEN o.es_correcta = 1 THEN 1
                        ELSE 0
                    END) AS correctas,

                    SUM(CASE
                        WHEN r.id_respuesta IS NOT NULL
                         AND o.es_correcta = 0 THEN 1
                        ELSE 0
                    END) AS incorrectas,

                    SUM(CASE
                        WHEN r.id_respuesta IS NULL THEN 1
                        ELSE 0
                    END) AS sin_responder

                FROM intentos_concurso i

                JOIN concurso_preguntas cp
                    ON cp.id_concurso = i.id_concurso

                JOIN preguntas p
                    ON p.id_pregunta = cp.id_pregunta

                JOIN areas a
                    ON a.id_area = p.id_area

                LEFT JOIN respuestas_concurso r
                    ON r.id_intento = i.id_intento
                   AND r.id_pregunta = p.id_pregunta

                LEFT JOIN opciones o
                    ON o.id_opcion = r.id_opcion

                WHERE i.id_estudiante = ?
                  AND i.estado = 'FINALIZADO'

                GROUP BY a.id_area, a.nombre

                UNION ALL

                SELECT
                    a.id_area,
                    a.nombre AS area,
                    COUNT(*) AS total,

                    SUM(CASE
                        WHEN o.es_correcta = 1 THEN 1
                        ELSE 0
                    END) AS correctas,

                    SUM(CASE
                        WHEN r.id_respuesta_actividad IS NOT NULL
                         AND o.es_correcta = 0 THEN 1
                        ELSE 0
                    END) AS incorrectas,

                    SUM(CASE
                        WHEN r.id_respuesta_actividad IS NULL THEN 1
                        ELSE 0
                    END) AS sin_responder

                FROM intentos_actividad i

                JOIN preguntas p
                    ON p.id_actividad = i.id_actividad

                JOIN areas a
                    ON a.id_area = p.id_area

                LEFT JOIN respuestas_actividad r
                    ON r.id_intento_actividad =
                       i.id_intento_actividad
                   AND r.id_pregunta = p.id_pregunta

                LEFT JOIN opciones o
                    ON o.id_opcion = r.id_opcion

                WHERE i.id_estudiante = ?
                  AND i.estado = 'FINALIZADO'

                GROUP BY a.id_area, a.nombre

            ) resultados

            GROUP BY resultados.id_area, resultados.area
            ORDER BY resultados.area
            """;

        return jdbc.query(sql, (rs, fila) -> {

            int total = rs.getInt("total_preguntas");
            int correctas = rs.getInt("correctas");
            int incorrectas = rs.getInt("incorrectas");
            int sinResponder = rs.getInt("sin_responder");

            double porcentaje = calcularPorcentaje(
                correctas, total
            );

            String diagnostico = clasificarArea(
                correctas,
                incorrectas,
                porcentaje
            );

            return new AreaDiagnosticoDTO(
                rs.getString("area"),
                total,
                correctas,
                incorrectas,
                sinResponder,
                porcentaje,
                diagnostico
            );

        }, idEstudiante, idEstudiante);
    }

    private List<TemaDiagnosticoDTO> obtenerDiagnosticoTemas(
        Long idEstudiante
    ) {

        String sql = """
            SELECT
                datos.id_tema,
                datos.area,
                datos.tema,
                COUNT(*) AS total_preguntas,
                COUNT(DISTINCT datos.id_pregunta)
                    AS preguntas_distintas,

                SUM(CASE
                    WHEN datos.es_correcta = 1 THEN 1
                    ELSE 0
                END) AS correctas,

                SUM(CASE
                    WHEN datos.respondida = 1
                     AND datos.es_correcta = 0 THEN 1
                    ELSE 0
                END) AS incorrectas,

                SUM(CASE
                    WHEN datos.respondida = 0 THEN 1
                    ELSE 0
                END) AS sin_responder

            FROM (

                -- Preguntas de concursos finalizados
                SELECT
                    t.id_tema,
                    a.nombre AS area,
                    t.nombre AS tema,
                    p.id_pregunta,

                    CASE
                        WHEN r.id_respuesta IS NULL
                        THEN 0 ELSE 1
                    END AS respondida,

                    COALESCE(o.es_correcta, 0)
                        AS es_correcta

                FROM intentos_concurso i

                JOIN concurso_preguntas cp
                    ON cp.id_concurso = i.id_concurso

                JOIN preguntas p
                    ON p.id_pregunta = cp.id_pregunta

                JOIN preguntas_temas pt
                    ON pt.id_pregunta = p.id_pregunta

                JOIN temas_academicos t
                    ON t.id_tema = pt.id_tema

                JOIN areas a
                    ON a.id_area = t.id_area

                LEFT JOIN respuestas_concurso r
                    ON r.id_intento = i.id_intento
                   AND r.id_pregunta = p.id_pregunta

                LEFT JOIN opciones o
                    ON o.id_opcion = r.id_opcion

                WHERE i.id_estudiante = ?
                  AND i.estado = 'FINALIZADO'

                UNION ALL

                -- Preguntas de actividades finalizadas
                SELECT
                    t.id_tema,
                    a.nombre AS area,
                    t.nombre AS tema,
                    p.id_pregunta,

                    CASE
                        WHEN r.id_respuesta_actividad IS NULL
                        THEN 0 ELSE 1
                    END AS respondida,

                    COALESCE(o.es_correcta, 0)
                        AS es_correcta

                FROM intentos_actividad i

                JOIN preguntas p
                    ON p.id_actividad = i.id_actividad

                JOIN preguntas_temas pt
                    ON pt.id_pregunta = p.id_pregunta

                JOIN temas_academicos t
                    ON t.id_tema = pt.id_tema

                JOIN areas a
                    ON a.id_area = t.id_area

                LEFT JOIN respuestas_actividad r
                    ON r.id_intento_actividad =
                       i.id_intento_actividad
                   AND r.id_pregunta = p.id_pregunta

                LEFT JOIN opciones o
                    ON o.id_opcion = r.id_opcion

                WHERE i.id_estudiante = ?
                  AND i.estado = 'FINALIZADO'

            ) datos

            GROUP BY
                datos.id_tema,
                datos.area,
                datos.tema

            ORDER BY datos.area, datos.tema
            """;

        return jdbc.query(sql, (rs, fila) -> {

            int total = rs.getInt("total_preguntas");
            int distintas = rs.getInt("preguntas_distintas");
            int correctas = rs.getInt("correctas");
            int incorrectas = rs.getInt("incorrectas");
            int sinResponder = rs.getInt("sin_responder");

            double porcentaje = calcularPorcentaje(
                correctas, total
            );

            // Una sola pregunta repetida no demuestra
            // dominio real de un tema.
            String diagnostico;

            if (correctas + incorrectas == 0) {
                diagnostico = "SIN_RESPUESTAS";

            } else if (
                distintas < 3 ||
                correctas + incorrectas < 5
            ) {
                diagnostico = "DATOS_INSUFICIENTES";

            } else if (porcentaje >= 80) {
                diagnostico = "FORTALEZA_PRELIMINAR";

            } else if (porcentaje >= 50) {
                diagnostico = "EN_PROCESO";

            } else {
                diagnostico = "REQUIERE_REFUERZO";
            }

            return new TemaDiagnosticoDTO(
                rs.getLong("id_tema"),
                rs.getString("area"),
                rs.getString("tema"),
                total,
                distintas,
                correctas,
                incorrectas,
                sinResponder,
                porcentaje,
                diagnostico
            );

        }, idEstudiante, idEstudiante);
    }

    private double calcularPorcentaje(
        int correctas,
        int total
    ) {
        return total == 0
            ? 0
            : Math.round(
                correctas * 10000.0 / total
            ) / 100.0;
    }

    private String clasificarArea(
        int correctas,
        int incorrectas,
        double porcentaje
    ) {
        int respondidas = correctas + incorrectas;

        if (respondidas == 0) {
            return "SIN_RESPUESTAS";
        }

        if (respondidas < 5) {
            return "DATOS_INSUFICIENTES";
        }

        if (porcentaje >= 80) {
            return "FORTALEZA_PRELIMINAR";
        }

        if (porcentaje >= 50) {
            return "EN_PROCESO";
        }

        return "REQUIERE_REFUERZO";
    }
}
