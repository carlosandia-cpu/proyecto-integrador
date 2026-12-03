package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class ControlPreguntaConcursoService {
    private final JdbcTemplate jdbc;
    private final ResultadoConcursoService resultados;
    public ControlPreguntaConcursoService(JdbcTemplate jdbc, ResultadoConcursoService resultados) {
        this.jdbc = jdbc;
        this.resultados = resultados;
    }
    public record PreguntaEstado(Long idPregunta, String estado, String motivoPenalizacion, int segundosRestantes) {}
    public record ControlDTO(Long idIntento, Long preguntaActual, List<PreguntaEstado> preguntas,
                             int segundosConcursoRestantes, boolean finalizado) {}
    private record Intento(long concurso, String estado, boolean vencido, int segundos) {}
    private Intento intento(Long id, boolean bloquear) {
        var datos = jdbc.query("""
            SELECT i.id_concurso, i.estado,
              NOW(3) >= DATE_ADD(i.inicio_en, INTERVAL c.duracion_minutos MINUTE) AS vencido,
              GREATEST(0, CEIL(TIMESTAMPDIFF(MICROSECOND, NOW(3),
               DATE_ADD(i.inicio_en, INTERVAL c.duracion_minutos MINUTE)) / 1000000.0)) AS segundos
            FROM intentos_concurso i JOIN concursos c ON c.id_concurso=i.id_concurso
            WHERE i.id_intento=?
            """ + (bloquear ? " FOR UPDATE" : ""),
            (rs,n) -> new Intento(rs.getLong("id_concurso"), rs.getString("estado"),
                                  rs.getBoolean("vencido"), rs.getInt("segundos")), id);
        if(datos.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Intento inexistente");
        return datos.get(0);
    }
    private void vencerPreguntas(Long id) {
        jdbc.update("""
          UPDATE control_preguntas_concurso
          SET estado='VENCIDA', motivo_penalizacion='TIEMPO_AGOTADO',
              fin_en=DATE_ADD(inicio_en, INTERVAL duracion_segundos SECOND)
          WHERE id_intento=? AND estado='ACTIVA'
            AND NOW(3)>=DATE_ADD(inicio_en, INTERVAL duracion_segundos SECOND)
        """,id);
    }
    private ControlDTO devolver(Long id, Intento intento) {
        var lista=jdbc.query("""
            SELECT id_pregunta, estado, motivo_penalizacion,
            CASE WHEN estado<>'ACTIVA' THEN 0 ELSE
                GREATEST(0,CEIL(TIMESTAMPDIFF(MICROSECOND,NOW(3),
                 DATE_ADD(inicio_en,INTERVAL duracion_segundos SECOND))/1000000.0))
            END AS restante
            FROM control_preguntas_concurso WHERE id_intento=? ORDER BY id_control
            """, (rs,n)->new PreguntaEstado(rs.getLong("id_pregunta"),rs.getString("estado"),
              rs.getString("motivo_penalizacion"),rs.getInt("restante")),id);
        Long actual=lista.stream().filter(p->p.estado().equals("ACTIVA"))
                         .map(PreguntaEstado::idPregunta).findFirst().orElse(null);
        return new ControlDTO(id,actual,lista,intento.segundos(),!intento.estado().equals("EN_CURSO")||intento.vencido());
    }
    private Intento actualizar(Long id) {
        Intento intento=intento(id,true);
        if(intento.estado().equals("EN_CURSO") && intento.vencido()) {
            resultados.cerrarSiVencido(id);
            return intento(id,false);
        }
        if(intento.estado().equals("EN_CURSO")) vencerPreguntas(id);
        return intento;
    }
    @Transactional
    public ControlDTO estado(Long id) { return devolver(id,actualizar(id)); }

    @Transactional
    public ControlDTO iniciarSiguiente(Long id) {
        Intento i=actualizar(id);
        if(!i.estado().equals("EN_CURSO")) return devolver(id,i);
        ControlDTO actual=devolver(id,i);
        if(actual.preguntaActual()!=null) return actual;
        var siguientes=jdbc.query("""
            SELECT p.id_pregunta,
              GREATEST(COALESCE(c.tiempo_pregunta_segundos,0), CASE WHEN COALESCE(a.codigo,ac.codigo,'MAT')='LECT' THEN 30 ELSE 60 END) AS duracion
            FROM concurso_preguntas cp
            JOIN preguntas p ON p.id_pregunta=cp.id_pregunta
            LEFT JOIN areas a ON a.id_area=p.id_area
            JOIN concursos c ON c.id_concurso=cp.id_concurso
            LEFT JOIN areas ac ON ac.id_area=c.id_area
            LEFT JOIN control_preguntas_concurso x ON x.id_intento=? AND x.id_pregunta=p.id_pregunta
            WHERE cp.id_concurso=? AND x.id_control IS NULL AND p.activa=1
            ORDER BY cp.orden,p.id_pregunta LIMIT 1
            """,(rs,n)->new long[]{rs.getLong("id_pregunta"),rs.getLong("duracion")},id,i.concurso());
        if(siguientes.isEmpty()) return actual;
        long[] p=siguientes.get(0);
        jdbc.update("""
            INSERT INTO control_preguntas_concurso (id_intento,id_pregunta,duracion_segundos,estado)
            VALUES (?,?,?,'ACTIVA')
            """,id,p[0],p[1]);
        return devolver(id,i);
    }

    @Transactional
    public ControlDTO responder(Long id, Long pregunta, Long opcion) {
        Intento i=actualizar(id);
        if(!i.estado().equals("EN_CURSO")) return devolver(id,i);
        var estados=jdbc.query("""
            SELECT estado FROM control_preguntas_concurso WHERE id_intento=? AND id_pregunta=? FOR UPDATE
            """,(rs,n)->rs.getString(1),id,pregunta);
        if(estados.isEmpty()||!estados.get(0).equals("ACTIVA"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pregunta vencida, penalizada o no iniciada");
        Integer valida=jdbc.queryForObject("""
            SELECT COUNT(*) FROM concurso_preguntas cp JOIN preguntas p ON p.id_pregunta=cp.id_pregunta
            JOIN opciones o ON o.id_pregunta=p.id_pregunta
            WHERE cp.id_concurso=? AND cp.id_pregunta=? AND o.id_opcion=? AND p.activa=1
            """,Integer.class,i.concurso(),pregunta,opcion);
        if(valida==null||valida==0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Opcion invalida");
        jdbc.update("""
            INSERT INTO respuestas_concurso (id_intento,id_pregunta,id_opcion)
            SELECT ?,?,? WHERE NOT EXISTS (
                SELECT 1 FROM respuestas_concurso WHERE id_intento=? AND id_pregunta=?
            )
            """,id,pregunta,opcion,id,pregunta);
        jdbc.update("""
            UPDATE control_preguntas_concurso SET estado='RESPONDIDA', fin_en=NOW(3)
            WHERE id_intento=? AND id_pregunta=? AND estado='ACTIVA'
            """,id,pregunta);
        return devolver(id,i);
    }

    @Transactional
    public ControlDTO penalizar(Long id, Long pregunta) {
        Intento i=actualizar(id);
        if(!i.estado().equals("EN_CURSO")) return devolver(id,i);
        jdbc.update("""
            UPDATE control_preguntas_concurso
            SET estado='PENALIZADA', motivo_penalizacion='CAMBIO_PESTANA',fin_en=NOW(3)
            WHERE id_intento=? AND id_pregunta=? AND estado='ACTIVA'
            """,id,pregunta);
        // No iniciar el reloj de la siguiente pregunta mientras el alumno está fuera.
        return devolver(id,i);
    }
}
