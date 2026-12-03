package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/** Un servidor controla el reloj y califica las evaluaciones tipo formulario. */
@Service
public class ControlEvaluacionDocenteService {
    private final JdbcTemplate jdbc;
    public ControlEvaluacionDocenteService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    private record Eval(String titulo, String descripcion, String lectura, Long imagenLectura,
                        Integer minutos, Integer segundosPregunta, String restriccion, boolean formulario, String accion,Integer segundosLectura) {}
    private record Sesion(long id, String etapa, int indice, LocalDateTime vence, LocalDateTime inicioPregunta, LocalDateTime inicio) {}
    private record Item(long id,String enunciado,int puntos,Long imagen) {}
    public record Respuesta(Long idPregunta, Long idOpcion) {}

    private long alumno(Authentication auth) {
        if(auth==null||!auth.isAuthenticated()||auth.getAuthorities().stream()
                .noneMatch(a->"ROLE_ESTUDIANTE".equals(a.getAuthority())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo para estudiantes");
        List<Long> ids=jdbc.query("""
            SELECT e.id_estudiante FROM estudiantes e JOIN usuarios u ON e.id_usuario=u.id_usuario
            WHERE u.correo=? AND u.rol='ESTUDIANTE' AND u.activo=1
            """,(rs,n)->rs.getLong(1),auth.getName());
        if(ids.size()!=1)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cuenta no disponible");
        return ids.get(0);
    }
    private void acceso(long alumno,long id) {
        Integer n=jdbc.queryForObject("""
            SELECT COUNT(*) FROM evaluaciones_docente ev
            JOIN matriculas m ON m.id_seccion=ev.id_seccion AND m.id_estudiante=? AND m.activa=1
            JOIN secciones_escolares s ON s.id_seccion=ev.id_seccion AND s.activo=1
            JOIN instituciones i ON i.id_institucion=s.id_institucion AND i.activo=1
            WHERE ev.id_evaluacion=? AND ev.publicada=1 AND ev.modo_formulario=1
            """,Integer.class,alumno,id);
        if(n==null||n!=1)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Evaluacion no disponible");
    }
    private Eval eval(long id){
        List<Eval> l=jdbc.query("""
            SELECT titulo,instrucciones,lectura,imagen_lectura_id,duracion_minutos,tiempo_pregunta_segundos,
                restriccion_salida,modo_formulario,accion_vencimiento,segundos_lectura FROM evaluaciones_docente WHERE id_evaluacion=?
            """,(rs,n)->{
                Number num=(Number)rs.getObject("imagen_lectura_id");
                Number minutos=(Number)rs.getObject("duracion_minutos");
                Number porPregunta=(Number)rs.getObject("tiempo_pregunta_segundos");
                return new Eval(rs.getString("titulo"),rs.getString("instrucciones"),rs.getString("lectura"),
                    num==null?null:num.longValue(),minutos==null?null:minutos.intValue(),
                    porPregunta==null?null:porPregunta.intValue(),rs.getString("restriccion_salida"),rs.getBoolean("modo_formulario"),rs.getString("accion_vencimiento"),rs.getObject("segundos_lectura",Integer.class));
            },id);
        if(l.size()!=1||!l.get(0).formulario())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Formulario inexistente");
        return l.get(0);
    }
    private Sesion sesion(long alumno,long id,boolean bloqueo){
        List<Sesion> l=jdbc.query("""
            SELECT id_sesion,etapa,indice_pregunta,vence_en,pregunta_iniciada_en,iniciado_en
            FROM sesiones_evaluacion WHERE id_estudiante=? AND id_evaluacion=?
            """+(bloqueo?" FOR UPDATE":""),(rs,n)->new Sesion(rs.getLong("id_sesion"),rs.getString("etapa"),
             rs.getInt("indice_pregunta"),fecha(rs.getTimestamp("vence_en")),fecha(rs.getTimestamp("pregunta_iniciada_en")),fecha(rs.getTimestamp("iniciado_en"))),alumno,id);
        return l.isEmpty()?null:l.get(0);
    }
    private static LocalDateTime fecha(Timestamp t){return t==null?null:t.toLocalDateTime();}
    private LocalDateTime ahora(){return jdbc.queryForObject("SELECT NOW(3)",(rs,n)->rs.getTimestamp(1).toLocalDateTime());}
    private List<Item> items(long id){return jdbc.query("""
        SELECT p.id_pregunta,p.enunciado,p.puntos,ip.id_imagen
        FROM evaluacion_preguntas ep JOIN preguntas p ON p.id_pregunta=ep.id_pregunta
        LEFT JOIN imagenes_preguntas_evaluacion ip ON ip.id_pregunta=p.id_pregunta
        WHERE ep.id_evaluacion=? ORDER BY ep.orden,p.id_pregunta
        """,(rs,n)->{
          Number img=(Number)rs.getObject("id_imagen");
          return new Item(rs.getLong("id_pregunta"),rs.getString("enunciado"),rs.getInt("puntos"),img==null?null:img.longValue());
        },id);}
    private void registrar(long sesion, Item item, Long opcion, String estado) {
        int puntos=0;
        if(opcion!=null){
            List<Integer> r=jdbc.query("SELECT es_correcta FROM opciones WHERE id_opcion=? AND id_pregunta=?",
                (rs,n)->rs.getInt(1),opcion,item.id());
            if(r.size()!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Respuesta fuera de la pregunta");
            puntos=r.get(0)==1?item.puntos():0;
        }
        jdbc.update("""
            INSERT INTO respuestas_sesion_evaluacion(id_sesion,id_pregunta,id_opcion,estado,puntos_obtenidos)
            VALUES(?,?,?,?,?)
            """,sesion,item.id(),opcion,estado,puntos);
    }
    private void avanzar(Sesion s,int indice,int cantidad,LocalDateTime ahora){
        if(indice+1>=cantidad){
            jdbc.update("UPDATE sesiones_evaluacion SET indice_pregunta=?,pregunta_iniciada_en=NULL WHERE id_sesion=?",indice+1,s.id());
            return;
        }
        jdbc.update("UPDATE sesiones_evaluacion SET indice_pregunta=?,pregunta_iniciada_en=? WHERE id_sesion=?",
            indice+1,Timestamp.valueOf(ahora),s.id());
    }
    private void cerrar(long alumno,long id,Sesion s,List<Item> items,LocalDateTime ahora){
        if("FINALIZADA".equals(s.etapa()))return;
        int max=items.stream().mapToInt(Item::puntos).sum();
        Integer valor=jdbc.queryForObject("""
            SELECT COALESCE(SUM(puntos_obtenidos),0) FROM respuestas_sesion_evaluacion WHERE id_sesion=?
            """,Integer.class,s.id());
        int puntos=valor==null?0:valor;
        jdbc.update("""
            INSERT INTO intentos_evaluacion(id_evaluacion,id_estudiante,puntaje_obtenido,puntaje_maximo)
            VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE id_evaluacion=id_evaluacion
            """,id,alumno,puntos,max);
        jdbc.update("UPDATE sesiones_evaluacion SET etapa='FINALIZADA',finalizada_en=? WHERE id_sesion=?",
            Timestamp.valueOf(ahora),s.id());
    }
    private Map<String,Object> estadoInterno(long alumno,long id){
        Eval e=eval(id);List<Item> items=items(id);Sesion s=sesion(alumno,id,true);
        LocalDateTime now=ahora();
        if(s!=null && !"FINALIZADA".equals(s.etapa())){
            if(s.vence()!=null&&!now.isBefore(s.vence()))cerrar(alumno,id,s,items,now);
            else if("LECTURA".equals(s.etapa()) && e.segundosLectura()!=null && !now.isBefore(s.inicio().plusSeconds(e.segundosLectura()))) {
                jdbc.update("UPDATE sesiones_evaluacion SET etapa='PREGUNTAS',pregunta_iniciada_en=? WHERE id_sesion=?",Timestamp.valueOf(now),s.id());
            }
            else if("PREGUNTAS".equals(s.etapa()) && s.indice()>=items.size())cerrar(alumno,id,s,items,now);
            else if("PREGUNTAS".equals(s.etapa()) && s.inicioPregunta()!=null && e.segundosPregunta()!=null &&
                    !now.isBefore(s.inicioPregunta().plusSeconds(e.segundosPregunta()))){
                registrar(s.id(),items.get(s.indice()),null,"VENCIDA");
                avanzar(s,s.indice(),items.size(),now);
                if("FINALIZAR".equals(e.accion()) || s.indice()+1>=items.size())cerrar(alumno,id,s,items,now);
            }
            s=sesion(alumno,id,true);
        }
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("idEvaluacion",id);r.put("titulo",e.titulo());r.put("descripcion",e.descripcion());
        r.put("restriccionSalida",e.restriccion());r.put("duracionMinutos",e.minutos());
        r.put("tiempoPreguntaSegundos",e.segundosPregunta());r.put("totalPreguntas",items.size());
        r.put("etapa",s==null?"NO_INICIADA":s.etapa());
        r.put("indicePregunta",s==null?0:s.indice());
        r.put("segundosLectura",s!=null && "LECTURA".equals(s.etapa()) && e.segundosLectura()!=null?restantes(now,s.inicio().plusSeconds(e.segundosLectura())):null);
        r.put("segundosTotal",s==null||s.vence()==null?null:restantes(now,s.vence()));
        r.put("segundosPregunta",s==null||s.inicioPregunta()==null||e.segundosPregunta()==null?null:
            restantes(now,s.inicioPregunta().plusSeconds(e.segundosPregunta())));
        if(s!=null && "LECTURA".equals(s.etapa())){
            r.put("lectura",e.lectura());r.put("idImagenLectura",e.imagenLectura());
        }
        if(s!=null && "PREGUNTAS".equals(s.etapa()) && s.indice()<items.size()){
            Item p=items.get(s.indice());Map<String,Object> pregunta=new LinkedHashMap<>();
            pregunta.put("idPregunta",p.id());pregunta.put("enunciado",p.enunciado());
            pregunta.put("puntos",p.puntos());pregunta.put("idImagen",p.imagen());
            pregunta.put("opciones",jdbc.query("""
                SELECT id_opcion AS idOpcion,texto FROM opciones WHERE id_pregunta=? ORDER BY orden,id_opcion
                """,(rs,n)->Map.of("idOpcion",rs.getLong("idOpcion"),"texto",rs.getString("texto")),p.id()));
            r.put("pregunta",pregunta);
        }
        if(s!=null && "FINALIZADA".equals(s.etapa())){
            List<Map<String,Object>> res=jdbc.queryForList("""
                SELECT puntaje_obtenido AS puntaje,puntaje_maximo AS maximo
                FROM intentos_evaluacion WHERE id_evaluacion=? AND id_estudiante=?
                """,id,alumno);
            if(!res.isEmpty())r.put("resultado",res.get(0));
        }
        return r;
    }
    private int restantes(LocalDateTime now,LocalDateTime end){
        return (int)Math.max(0,Math.ceil(Duration.between(now,end).toMillis()/1000.0));
    }
    @Transactional
    public Map<String,Object> estado(Authentication auth,long id){
        long a=alumno(auth);acceso(a,id);return estadoInterno(a,id);
    }
    @Transactional
    public Map<String,Object> iniciar(Authentication auth,long id){
        long a=alumno(auth);acceso(a,id);Eval e=eval(id);
        Integer previo=jdbc.queryForObject("SELECT COUNT(*) FROM intentos_evaluacion WHERE id_evaluacion=? AND id_estudiante=?",
            Integer.class,id,a);
        if(previo!=null&&previo>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Evaluacion ya entregada");
        LocalDateTime now=ahora();
        String etapa=(e.lectura()!=null&&!e.lectura().isBlank())||e.imagenLectura()!=null?"LECTURA":"PREGUNTAS";
        jdbc.update("""
            INSERT IGNORE INTO sesiones_evaluacion(id_evaluacion,id_estudiante,etapa,indice_pregunta,iniciado_en,vence_en,pregunta_iniciada_en)
            VALUES(?,?,?,0,?,?,?)
            """,id,a,etapa,Timestamp.valueOf(now),
            e.minutos()==null?null:Timestamp.valueOf(now.plusMinutes(e.minutos())),
            "LECTURA".equals(etapa)?null:Timestamp.valueOf(now));
        return estadoInterno(a,id);
    }
    @Transactional
    public Map<String,Object> continuar(Authentication auth,long id){
        long a=alumno(auth);acceso(a,id);estadoInterno(a,id);
        Sesion s=sesion(a,id,true);
        if(s==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Inicia la evaluacion primero");
        if("LECTURA".equals(s.etapa()))jdbc.update("""
            UPDATE sesiones_evaluacion SET etapa='PREGUNTAS',pregunta_iniciada_en=? WHERE id_sesion=?
            """,Timestamp.valueOf(ahora()),s.id());
        return estadoInterno(a,id);
    }
    @Transactional
    public Map<String,Object> responder(Authentication auth,long id,Respuesta r){
        long a=alumno(auth);acceso(a,id);estadoInterno(a,id);
        Sesion s=sesion(a,id,true);
        List<Item> preguntas=items(id);
        if(s==null||!"PREGUNTAS".equals(s.etapa())||s.indice()>=preguntas.size())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pregunta no activa o evaluacion terminada");
        Item p=preguntas.get(s.indice());
        if(r==null||r.idPregunta()==null||r.idOpcion()==null||r.idPregunta()!=p.id())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Respuesta invalida");
        registrar(s.id(),p,r.idOpcion(),"RESPONDIDA");
        avanzar(s,s.indice(),preguntas.size(),ahora());
        return estadoInterno(a,id);
    }
    @Transactional
    public Map<String,Object> omitir(Authentication auth,long id){
        long a=alumno(auth);acceso(a,id);estadoInterno(a,id);
        Sesion s=sesion(a,id,true);List<Item> p=items(id);
        if(s==null||!"PREGUNTAS".equals(s.etapa())||s.indice()>=p.size())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pregunta no activa");
        registrar(s.id(),p.get(s.indice()),null,"OMITIDA");avanzar(s,s.indice(),p.size(),ahora());
        return estadoInterno(a,id);
    }
    @Transactional
    public Map<String,Object> penalizar(Authentication auth,long id,int indice,String etapa){
        long a=alumno(auth);acceso(a,id);Map<String,Object> actual=estadoInterno(a,id);
        Sesion s=sesion(a,id,true);Eval e=eval(id);
        if(s==null||s.indice()!=indice||!s.etapa().equals(etapa)||"FINALIZADA".equals(s.etapa())||"NINGUNA".equals(e.restriccion()))return actual;
        if("FINALIZAR".equals(e.restriccion()))cerrar(a,id,s,items(id),ahora());
        else if("PREGUNTAS".equals(s.etapa())&&s.indice()<items(id).size()){
            List<Item> p=items(id);registrar(s.id(),p.get(s.indice()),null,"PENALIZADA");
            avanzar(s,s.indice(),p.size(),ahora());
        }
        return estadoInterno(a,id);
    }
    @Transactional
    public Map<String,Object> finalizar(Authentication auth,long id){
        long a=alumno(auth);acceso(a,id);estadoInterno(a,id);
        Sesion s=sesion(a,id,true);
        if(s==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Inicia la prueba primero");
        cerrar(a,id,s,items(id),ahora());return estadoInterno(a,id);
    }
}
