package com.smartia.usuario.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.*;

/** Evaluaciones oficiales: calificación solo en backend, jamás delegada a Gemini. */
@Service
public class EvaluacionDocenteService {
    private final JdbcTemplate jdbc;
    public EvaluacionDocenteService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    private long identidad(Authentication auth, String rol, String tabla, String pk) {
        if(auth==null||!auth.isAuthenticated()||auth.getAuthorities().stream()
            .noneMatch(a -> ("ROLE_"+rol).equals(a.getAuthority())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Acceso no autorizado");
        List<Long> rows=jdbc.query("SELECT t."+pk+" FROM "+tabla+" t JOIN usuarios u ON u.id_usuario=t.id_usuario WHERE u.correo=? AND u.rol=? AND u.activo=1",
                (rs,n)->rs.getLong(1),auth.getName(),rol);
        if(rows.size()!=1) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Perfil no encontrado");
        return rows.get(0);
    }
    private long docente(Authentication auth){return identidad(auth,"DOCENTE","docentes","id_docente");}
    private long estudiante(Authentication auth){return identidad(auth,"ESTUDIANTE","estudiantes","id_estudiante");}
    private void verificarCreador(long doc,long eval) {
        Integer c=jdbc.queryForObject("SELECT COUNT(*) FROM evaluaciones_docente WHERE id_evaluacion=? AND id_docente=?",Integer.class,eval,doc);
        if(c==null||c==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Evaluacion no encontrada");
    }
    private void verificarAlumno(long alumno,long evaluacion){
        Integer existe=jdbc.queryForObject("""
            SELECT COUNT(*) FROM evaluaciones_docente ev
            JOIN matriculas m ON m.id_seccion=ev.id_seccion AND m.id_estudiante=? AND m.activa=1
            JOIN secciones_escolares s ON s.id_seccion=ev.id_seccion AND s.activo=1
            JOIN instituciones i ON i.id_institucion=s.id_institucion AND i.activo=1
            WHERE ev.id_evaluacion=? AND ev.publicada=1
            """,Integer.class,alumno,evaluacion);
        if(existe==null||existe==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Evaluacion no disponible para el estudiante");
    }

    public record CrearEntrada(Long idSeccion,Integer idArea,String titulo,String instrucciones,List<Long> preguntas) {}
    public record RespuestaEntrada(Long idPregunta,Long idOpcion) {}
    public record EntregaEntrada(List<RespuestaEntrada> respuestas) {}
    public record OpcionDTO(Long idOpcion,String texto) {}
    public record PreguntaDTO(Long idPregunta,String enunciado,int puntos,String contenidoLectura,List<OpcionDTO> opciones) {}

    public List<Map<String,Object>> banco(Authentication auth){
        docente(auth);
        return jdbc.queryForList("""
            SELECT p.id_pregunta AS idPregunta,p.id_area AS idArea,a.nombre AS area,
                   p.enunciado,p.puntos FROM preguntas p
            JOIN areas a ON a.id_area=p.id_area
            WHERE p.activa=1 AND p.codigo NOT LIKE 'EV%' AND EXISTS(SELECT 1 FROM opciones o WHERE o.id_pregunta=p.id_pregunta)
            ORDER BY a.nombre,p.id_pregunta
            """);
    }

    @Transactional
    public Map<String,Object> crear(Authentication auth,CrearEntrada e){
        long doc=docente(auth);
        if(e==null||e.idSeccion()==null||e.idArea()==null||e.titulo()==null||e.preguntas()==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos incompletos");
        String titulo=e.titulo().trim();
        List<Long> ids=e.preguntas();
        if(titulo.length()<4||titulo.length()>180||ids.isEmpty()||ids.size()>30||
                ids.stream().anyMatch(Objects::isNull)||new HashSet<>(ids).size()!=ids.size())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Titulo o preguntas invalidos");
        Integer asignado=jdbc.queryForObject("""
            SELECT COUNT(*) FROM docente_seccion_materia dsm
            JOIN secciones_escolares s ON s.id_seccion=dsm.id_seccion AND s.activo=1
            WHERE dsm.id_docente=? AND dsm.id_seccion=? AND dsm.id_area=?
            """,Integer.class,doc,e.idSeccion(),e.idArea());
        if(asignado==null||asignado==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"No dictas esa materia en esa seccion");
        for(long id:ids){
            Integer valido=jdbc.queryForObject("""
                SELECT COUNT(*) FROM preguntas p WHERE p.id_pregunta=? AND p.id_area=? AND p.activa=1
                AND p.codigo NOT LIKE 'EV%' AND EXISTS(SELECT 1 FROM opciones o WHERE o.id_pregunta=p.id_pregunta)
                """,Integer.class,id,e.idArea());
            if(valido==null||valido==0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Pregunta fuera de la materia o inexistente: "+id);
        }
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{
            PreparedStatement ps=con.prepareStatement("""
                INSERT INTO evaluaciones_docente(id_docente,id_seccion,id_area,titulo,instrucciones,publicada)
                VALUES(?,?,?,?,?,1)
                """,Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,doc);ps.setLong(2,e.idSeccion());ps.setInt(3,e.idArea());ps.setString(4,titulo);
            ps.setString(5,e.instrucciones()==null?null:e.instrucciones().trim());return ps;
        },key);
        long id=key.getKey().longValue();
        for(int k=0;k<ids.size();k++)jdbc.update("INSERT INTO evaluacion_preguntas(id_evaluacion,id_pregunta,orden) VALUES(?,?,?)",id,ids.get(k),k+1);
        return Map.of("idEvaluacion",id,"titulo",titulo,"preguntas",ids.size());
    }

    public List<Map<String,Object>> misEvaluaciones(Authentication auth){
        long doc=docente(auth);
        return jdbc.queryForList("""
            SELECT ev.id_evaluacion AS idEvaluacion,ev.titulo,ev.instrucciones,
                a.nombre AS area,s.nivel,s.grado,s.letra,s.anio,ev.publicada,(SELECT nombre FROM instituciones WHERE id_institucion=s.id_institucion) AS institucion,
                (SELECT COUNT(*) FROM intentos_evaluacion ie WHERE ie.id_evaluacion=ev.id_evaluacion) AS entregas
            FROM evaluaciones_docente ev
            JOIN secciones_escolares s ON s.id_seccion=ev.id_seccion
            JOIN areas a ON a.id_area=ev.id_area
            WHERE ev.id_docente=? ORDER BY ev.id_evaluacion DESC
            """,doc);
    }

    public Map<String,Boolean> publicacion(Authentication auth,long id,boolean mostrar){
        verificarCreador(docente(auth),id);
        jdbc.update("UPDATE evaluaciones_docente SET publicada=? WHERE id_evaluacion=?",mostrar,id);
        return Map.of("publicada",mostrar);
    }
    public List<Map<String,Object>> resultados(Authentication auth,long idEvaluacion){
        verificarCreador(docente(auth),idEvaluacion);
        return jdbc.queryForList("""
            SELECT e.id_estudiante AS idEstudiante,u.nombre,u.apellidos,
                ie.puntaje_obtenido AS puntaje,ie.puntaje_maximo AS maximo,
                ie.finalizada_en AS fecha
            FROM intentos_evaluacion ie JOIN estudiantes e ON e.id_estudiante=ie.id_estudiante
            JOIN usuarios u ON u.id_usuario=e.id_usuario
            WHERE ie.id_evaluacion=? ORDER BY ie.finalizada_en DESC
            """,idEvaluacion);
    }

    public List<Map<String,Object>> evaluacionesAlumno(Authentication auth){
        long est=estudiante(auth);
        return jdbc.queryForList("""
            SELECT ev.id_evaluacion AS idEvaluacion,ev.titulo,ev.instrucciones,
                a.nombre AS area,s.nivel,s.grado,s.letra,s.anio,ev.modo_formulario AS modoFormulario,
                ie.puntaje_obtenido AS puntaje,ie.puntaje_maximo AS maximo,
                (ie.id_intento IS NOT NULL) AS entregada
            FROM evaluaciones_docente ev JOIN matriculas m ON m.id_seccion=ev.id_seccion
            JOIN secciones_escolares s ON s.id_seccion=ev.id_seccion AND s.activo=1
            JOIN instituciones i ON i.id_institucion=s.id_institucion AND i.activo=1
            JOIN areas a ON a.id_area=ev.id_area
            LEFT JOIN intentos_evaluacion ie ON ie.id_evaluacion=ev.id_evaluacion AND ie.id_estudiante=m.id_estudiante
            WHERE m.id_estudiante=? AND m.activa=1 AND ev.publicada=1
            ORDER BY ev.id_evaluacion DESC
            """,est);
    }

    public List<PreguntaDTO> preguntas(Authentication auth,long idEvaluacion){
        long est=estudiante(auth);verificarAlumno(est,idEvaluacion);
        Integer formulario=jdbc.queryForObject("SELECT modo_formulario FROM evaluaciones_docente WHERE id_evaluacion=?",Integer.class,idEvaluacion);
        if(formulario!=null&&formulario==1)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Inicia el formulario para ver una pregunta a la vez");
        Integer terminado=jdbc.queryForObject("SELECT COUNT(*) FROM intentos_evaluacion WHERE id_evaluacion=? AND id_estudiante=?",Integer.class,idEvaluacion,est);
        if(terminado!=null&&terminado>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Esta evaluacion ya fue entregada");
        return jdbc.query("""
            SELECT p.id_pregunta,p.enunciado,p.puntos,a.contenido_lectura
            FROM evaluacion_preguntas ep JOIN preguntas p ON p.id_pregunta=ep.id_pregunta
            LEFT JOIN actividades a ON a.id_actividad=p.id_actividad
            WHERE ep.id_evaluacion=? ORDER BY ep.orden
            """,(rs,n)->new PreguntaDTO(rs.getLong("id_pregunta"),rs.getString("enunciado"),rs.getInt("puntos"),rs.getString("contenido_lectura"),
                jdbc.query("SELECT id_opcion,texto FROM opciones WHERE id_pregunta=? ORDER BY orden,id_opcion",
                  (ro,no)->new OpcionDTO(ro.getLong("id_opcion"),ro.getString("texto")),rs.getLong("id_pregunta"))),idEvaluacion);
    }

    @Transactional
    public Map<String,Object> entregar(Authentication auth,long idEvaluacion,EntregaEntrada entrada){
        long est=estudiante(auth);verificarAlumno(est,idEvaluacion);
        Integer esFormulario=jdbc.queryForObject("SELECT modo_formulario FROM evaluaciones_docente WHERE id_evaluacion=?",Integer.class,idEvaluacion);
        if(esFormulario!=null&&esFormulario==1)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Utiliza el flujo de evaluacion cronometrada");
        if(entrada==null||entrada.respuestas()==null||entrada.respuestas().size()>30)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Respuestas requeridas (maximo 30)");
        List<Map<String,Object>> preguntas=jdbc.queryForList("""
            SELECT p.id_pregunta,p.puntos FROM evaluacion_preguntas ep
            JOIN preguntas p ON p.id_pregunta=ep.id_pregunta
            WHERE ep.id_evaluacion=? ORDER BY ep.orden
            """,idEvaluacion);
        Map<Long,Long> respuesta=new HashMap<>();
        for(RespuestaEntrada r:entrada.respuestas()){
            if(r==null||r.idPregunta()==null||r.idOpcion()==null||respuesta.putIfAbsent(r.idPregunta(),r.idOpcion())!=null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Respuestas duplicadas o incompletas");
        }
        Set<Long> idsPermitidos=new HashSet<>();int maximo=0;int puntos=0;int correctas=0;
        for(Map<String,Object> p:preguntas){
            long id=((Number)p.get("id_pregunta")).longValue();idsPermitidos.add(id);
            int valor=((Number)p.get("puntos")).intValue();maximo+=valor;
            Long seleccion=respuesta.get(id);
            if(seleccion!=null){
                List<Integer> datos=jdbc.query("SELECT es_correcta FROM opciones WHERE id_opcion=? AND id_pregunta=?",
                    (rs,n)->rs.getInt(1),seleccion,id);
                if(datos.size()!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Opcion invalida para pregunta "+id);
                if(datos.get(0)==1){puntos+=valor;correctas++;}
            }
        }
        if(!idsPermitidos.containsAll(respuesta.keySet()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Pregunta ajena a esta evaluacion");
        if(maximo==0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Evaluacion sin preguntas");
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        int finalPuntos=puntos;int finalMax=maximo;
        try{
            jdbc.update(conn->{
                PreparedStatement ps=conn.prepareStatement("""
                    INSERT INTO intentos_evaluacion(id_evaluacion,id_estudiante,puntaje_obtenido,puntaje_maximo)
                    VALUES(?,?,?,?)
                    """,Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1,idEvaluacion);ps.setLong(2,est);ps.setInt(3,finalPuntos);ps.setInt(4,finalMax);return ps;
            },key);
        }catch(DataIntegrityViolationException ex){
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Ya entregaste esta evaluacion");
        }
        long intento=key.getKey().longValue();
        for(Map.Entry<Long,Long> r:respuesta.entrySet())
            jdbc.update("INSERT INTO respuestas_evaluacion(id_intento,id_pregunta,id_opcion) VALUES(?,?,?)",intento,r.getKey(),r.getValue());
        return Map.of("puntaje",puntos,"maximo",maximo,"correctas",correctas,
            "total",preguntas.size(),"porcentaje",Math.round(puntos*10000.0/maximo)/100.0);
    }
}
