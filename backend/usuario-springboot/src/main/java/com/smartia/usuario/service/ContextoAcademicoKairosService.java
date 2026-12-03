package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

/**
 * Prepara para Kairos un resumen academico real, limitado y autorizado.
 * No envia nombres, correos, credenciales ni respuestas individuales a Gemini.
 */
@Service
public class ContextoAcademicoKairosService {

    private final JdbcTemplate jdbc;
    private final DiagnosticoService diagnosticos;

    public ContextoAcademicoKairosService(
            JdbcTemplate jdbc, DiagnosticoService diagnosticos) {
        this.jdbc = jdbc;
        this.diagnosticos = diagnosticos;
    }

    public String obtener(Authentication autenticacion) {
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Debes iniciar sesion para usar Kairos");
        }
        boolean estudiante = autenticacion.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ESTUDIANTE".equals(a.getAuthority()));
        if (!estudiante) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Kairos academico requiere una cuenta de estudiante");
        }

        List<Long> ids = jdbc.query("""
            SELECT e.id_estudiante
            FROM estudiantes e
            JOIN usuarios u ON u.id_usuario = e.id_usuario
            WHERE u.correo = ? AND u.activo = TRUE
            """, (rs, fila) -> rs.getLong("id_estudiante"),
            autenticacion.getName());

        if (ids.size() != 1) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "No se encontro el perfil del estudiante autenticado");
        }

        var diagnostico = diagnosticos.obtenerDiagnostico(ids.get(0));
        StringBuilder salida = new StringBuilder();
        salida.append("RESUMEN DE RENDIMIENTO ACADEMICO DE SMARTIA. ")
            .append("Incluye solo actividades y concursos finalizados. ")
            .append("Los porcentajes corresponden a correctas/total e incluyen sin responder. ")
            .append("Multiples intentos pueden repetir la misma pregunta.\n");

        if (diagnostico.areas().isEmpty()) {
            salida.append("No existen evaluaciones finalizadas para calcular rendimiento.\n");
        } else {
            salida.append("RENDIMIENTO POR MATERIA:\n");
            for (var area : diagnostico.areas()) {
                salida.append("- ").append(area.area())
                    .append(": ").append(area.correctas()).append(" correctas, ")
                    .append(area.incorrectas()).append(" incorrectas, ")
                    .append(area.sinResponder()).append(" sin responder, de ")
                    .append(area.totalPreguntas()).append(" registros. ")
                    .append(String.format(Locale.ROOT, "%.2f", area.porcentajeAciertos()))
                    .append("% de aciertos. Clasificacion: ")
                    .append(area.diagnostico()).append(".\n");
            }
        }

        if (diagnostico.temas().isEmpty()) {
            salida.append("No hay resultados de temas concretos registrados.\n");
        } else {
            salida.append("RENDIMIENTO POR TEMA:\n");
            for (var tema : diagnostico.temas()) {
                salida.append("- ").append(tema.area())
                    .append(" / ").append(tema.tema())
                    .append(": ").append(tema.correctas()).append(" correctas, ")
                    .append(tema.incorrectas()).append(" incorrectas, ")
                    .append(tema.sinResponder()).append(" sin responder, de ")
                    .append(tema.totalPreguntas()).append(" registros; ")
                    .append(tema.preguntasDistintas()).append(" pregunta(s) distinta(s); ")
                    .append(String.format(Locale.ROOT, "%.2f", tema.porcentajeAciertos()))
                    .append("% de aciertos. Clasificacion: ")
                    .append(tema.diagnostico()).append(".\n");
            }
        }

        salida.append("INTERPRETACION: si la clasificacion es DATOS_INSUFICIENTES, ")
            .append("no presentes un tema como deficiencia demostrada, aunque si ")
            .append("puedes recomendar preguntas nuevas para practicarlo. ")
            .append("No hay datos de errores de procedimiento o de examenes de docentes ")
            .append("que no esten recogidos en el diagnostico.\n");
        return salida.toString();
    }
}
