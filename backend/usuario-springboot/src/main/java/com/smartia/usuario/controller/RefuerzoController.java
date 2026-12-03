package com.smartia.usuario.controller;

import com.smartia.usuario.service.DiagnosticoService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/kairos/refuerzos")
public class RefuerzoController {
    private final JdbcTemplate jdbc;
    private final DiagnosticoService diagnostico;
    public RefuerzoController(JdbcTemplate jdbc, DiagnosticoService diagnostico) {
        this.jdbc=jdbc; this.diagnostico=diagnostico;
    }
    private long alumno(Authentication auth){
        return jdbc.queryForObject("SELECT e.id_estudiante FROM estudiantes e JOIN usuarios u USING(id_usuario) WHERE u.correo=? AND u.activo=1",Long.class,auth.getName());
    }
    @GetMapping
    public List<Map<String,Object>> historial(Authentication auth){
        return jdbc.queryForList("""
            SELECT r.id_refuerzo idRefuerzo,r.objetivo,p.enunciado,r.creado_en fecha,
                   o.es_correcta correcta,IF(r.id_opcion IS NULL,NULL,p.explicacion) explicacion
            FROM refuerzos r JOIN preguntas p USING(id_pregunta) LEFT JOIN opciones o ON o.id_opcion=r.id_opcion
            WHERE r.id_estudiante=? ORDER BY r.id_refuerzo DESC LIMIT 50
            """,alumno(auth));
    }
    @PostMapping
    @Transactional
    public Map<String,Object> iniciar(Authentication auth){
        long est=alumno(auth);
        jdbc.queryForObject("SELECT id_estudiante FROM estudiantes WHERE id_estudiante=? FOR UPDATE",Long.class,est);
        var pendientes=jdbc.queryForList("SELECT id_refuerzo FROM refuerzos WHERE id_estudiante=? AND id_opcion IS NULL ORDER BY id_refuerzo DESC LIMIT 1",Long.class,est);
        long id;
        if(!pendientes.isEmpty()) id=pendientes.get(0);
        else {
            var tema=diagnostico.obtenerDiagnostico(est).temas().stream().filter(t->t.totalPreguntas()>0)
                .min(Comparator.comparingDouble(DiagnosticoService.TemaDiagnosticoDTO::porcentajeAciertos))
                .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Completa primero una práctica con preguntas por tema."));
            var preguntas=jdbc.queryForList("""
                SELECT p.id_pregunta FROM preguntas_temas pt JOIN preguntas p USING(id_pregunta)
                WHERE pt.id_tema=? AND p.activa=1 AND p.codigo NOT LIKE 'EV%'
                AND EXISTS(SELECT 1 FROM opciones o WHERE o.id_pregunta=p.id_pregunta)
                ORDER BY (SELECT COUNT(*) FROM refuerzos r WHERE r.id_pregunta=p.id_pregunta AND r.id_estudiante=?),p.id_pregunta LIMIT 1
                """,Long.class,tema.idTema(),est);
            if(preguntas.isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"Sin ejercicios disponibles para este tema.");
            jdbc.update("INSERT INTO refuerzos(id_estudiante,id_pregunta,objetivo) VALUES(?,?,?)",est,preguntas.get(0),tema.tema());
            id=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        }
        var item=jdbc.queryForMap("SELECT id_refuerzo idRefuerzo,id_pregunta idPregunta,objetivo,enunciado FROM refuerzos JOIN preguntas USING(id_pregunta) WHERE id_refuerzo=?",id);
        item.put("opciones",jdbc.queryForList("SELECT id_opcion idOpcion,texto FROM opciones WHERE id_pregunta=? ORDER BY orden",item.get("idPregunta")));
        return item;
    }
    public record Eleccion(long idOpcion){}
    @PostMapping("/{id}/responder")
    @Transactional
    public Map<String,Object> responder(Authentication auth,@PathVariable long id,@RequestBody Eleccion dato){
        long est=alumno(auth);
        int n=jdbc.update("""
            UPDATE refuerzos r JOIN opciones o ON o.id_pregunta=r.id_pregunta SET r.id_opcion=o.id_opcion
            WHERE r.id_refuerzo=? AND r.id_estudiante=? AND r.id_opcion IS NULL AND o.id_opcion=?
            """,id,est,dato.idOpcion());
        if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"El ejercicio no admite esa respuesta.");
        return jdbc.queryForMap("""
            SELECT o.es_correcta correcta,p.explicacion,r.objetivo,
               (SELECT texto FROM opciones WHERE id_pregunta=p.id_pregunta AND es_correcta=1 LIMIT 1) solucion
            FROM refuerzos r JOIN preguntas p USING(id_pregunta) JOIN opciones o ON o.id_opcion=r.id_opcion
            WHERE r.id_refuerzo=?
            """,id);
    }
    @GetMapping("/revision/{tipo}/{id}")
    public List<Map<String,Object>> revision(Authentication auth,@PathVariable String tipo,@PathVariable long id){
        if ("concurso".equals(tipo)) {
            return jdbc.queryForList("""
                SELECT p.id_pregunta id,p.enunciado,
                       CASE WHEN pc.id_control IS NULL OR pc.estado='RESPONDIDA' THEN o.texto ELSE NULL END elegida,
                       CASE WHEN (pc.id_control IS NULL OR pc.estado='RESPONDIDA') AND o.es_correcta=1 THEN 1 ELSE 0 END correcta
                FROM intentos_concurso i JOIN concurso_preguntas cp ON cp.id_concurso=i.id_concurso JOIN preguntas p USING(id_pregunta)
                LEFT JOIN respuestas_concurso r ON r.id_intento=i.id_intento AND r.id_pregunta=p.id_pregunta
                LEFT JOIN opciones o ON o.id_opcion=r.id_opcion
                LEFT JOIN control_preguntas_concurso pc ON pc.id_intento=i.id_intento AND pc.id_pregunta=p.id_pregunta
                WHERE i.id_intento=? AND i.id_estudiante=? AND i.estado='FINALIZADO'
                ORDER BY cp.orden
                """, id, alumno(auth));
        }
        String base;
        switch(tipo){
            case "practica" -> base="""
                FROM intentos_actividad i JOIN preguntas p ON p.id_actividad=i.id_actividad AND p.activa=1
                LEFT JOIN respuestas_actividad r ON r.id_intento_actividad=i.id_intento_actividad AND r.id_pregunta=p.id_pregunta
                LEFT JOIN opciones o ON o.id_opcion=r.id_opcion WHERE i.id_intento_actividad=? AND i.id_estudiante=? AND i.estado='FINALIZADO'
                """;
            case "evaluacion" -> base="""
                FROM sesiones_evaluacion i JOIN evaluacion_preguntas ep ON ep.id_evaluacion=i.id_evaluacion JOIN preguntas p USING(id_pregunta)
                LEFT JOIN respuestas_sesion_evaluacion r ON r.id_sesion=i.id_sesion AND r.id_pregunta=p.id_pregunta
                LEFT JOIN opciones o ON o.id_opcion=r.id_opcion WHERE i.id_evaluacion=? AND i.id_estudiante=? AND i.etapa='FINALIZADA'
                """;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Tipo de actividad inválido");
        }
        return jdbc.queryForList("""
            SELECT p.id_pregunta id,p.enunciado,o.texto elegida,o.es_correcta correcta,p.explicacion,
                   (SELECT texto FROM opciones WHERE id_pregunta=p.id_pregunta AND es_correcta=1 LIMIT 1) solucion,
                   (SELECT GROUP_CONCAT(t.nombre SEPARATOR ', ') FROM preguntas_temas pt JOIN temas_academicos t USING(id_tema) WHERE pt.id_pregunta=p.id_pregunta) temas
            """+base+" ORDER BY p.id_pregunta",id,alumno(auth));
    }
    @GetMapping("/concursos")
    public List<Map<String,Object>> historialConcursos(Authentication auth){
        return jdbc.queryForList("""
            SELECT i.id_intento idIntento,i.id_concurso idConcurso,c.titulo,a.nombre area,
                   i.numero_intento numeroIntento,i.puntaje_obtenido puntaje,i.fin_en fecha,
                   TIMESTAMPDIFF(SECOND,i.inicio_en,i.fin_en) tiempoSegundos
            FROM intentos_concurso i JOIN concursos c USING(id_concurso) JOIN areas a USING(id_area)
            WHERE i.id_estudiante=? AND i.estado='FINALIZADO' AND i.fin_en IS NOT NULL
            ORDER BY i.fin_en DESC,i.id_intento DESC
            """,alumno(auth));
    }
    @GetMapping("/evolucion")
    public List<Map<String,Object>> evolucion(Authentication auth){
        long id=alumno(auth);
        return jdbc.queryForList("""
            SELECT DATE(fecha) dia, tipo, COUNT(*) intentos, ROUND(AVG(porcentaje),1) porcentaje FROM (
              SELECT i.fin_en fecha,'Práctica' tipo,100*i.puntaje_obtenido/NULLIF((SELECT SUM(p.puntos) FROM preguntas p WHERE p.id_actividad=i.id_actividad AND p.activa=1),0) porcentaje FROM intentos_actividad i WHERE i.id_estudiante=? AND i.estado='FINALIZADO'
              UNION ALL SELECT i.fin_en,'Concurso',100*i.puntaje_obtenido/NULLIF((SELECT SUM(p.puntos) FROM concurso_preguntas cp JOIN preguntas p USING(id_pregunta) WHERE cp.id_concurso=i.id_concurso),0) FROM intentos_concurso i WHERE i.id_estudiante=? AND i.estado='FINALIZADO'
              UNION ALL SELECT finalizada_en,'Evaluación',100*puntaje_obtenido/NULLIF(puntaje_maximo,0) FROM intentos_evaluacion WHERE id_estudiante=?
            ) resultados GROUP BY DATE(fecha),tipo ORDER BY dia DESC,tipo LIMIT 90
            """,id,id,id);
    }
}
