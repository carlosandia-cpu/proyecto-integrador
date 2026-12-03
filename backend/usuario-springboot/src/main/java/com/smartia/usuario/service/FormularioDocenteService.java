package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.*;

@Service
public class FormularioDocenteService {
    private final JdbcTemplate jdbc;
    public FormularioDocenteService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record OpcionNueva(String texto, boolean correcta) {}
    public record PreguntaNueva(String enunciado, int puntos, Long idImagen, List<OpcionNueva> opciones) {}
    public record Entrada(Long idSeccion, Integer idArea, String titulo, String descripcion,
                          Integer duracionMinutos, Integer tiempoPreguntaSegundos, String restriccionSalida,
                          String lectura, Long idImagenLectura, List<PreguntaNueva> preguntas, List<Long> preguntasBanco, String accionVencimiento, Integer segundosLectura, Long idTema) {}
    public record Imagen(byte[] bytes, String mime) {}

    private long docente(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getAuthorities().stream()
            .noneMatch(a -> "ROLE_DOCENTE".equals(a.getAuthority())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo para docentes");
        List<Long> ids = jdbc.query("""
            SELECT d.id_docente FROM docentes d JOIN usuarios u ON u.id_usuario=d.id_usuario
            WHERE u.correo=? AND u.activo=1 AND u.rol='DOCENTE'
            """,(rs,n)->rs.getLong(1),auth.getName());
        if(ids.size()!=1)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cuenta docente no disponible");
        return ids.get(0);
    }
    private static String texto(String s, int max, String campo) {
        if(s==null || s.isBlank() || s.trim().length()>max)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Campo invalido: "+campo);
        return s.trim();
    }
    private void verificarImagen(long idDocente, Long imagen) {
        if(imagen==null)return;
        Integer c=jdbc.queryForObject("SELECT COUNT(*) FROM imagenes_evaluacion WHERE id_imagen=? AND id_docente=?",
            Integer.class,imagen,idDocente);
        if(c==null||c!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Imagen no disponible");
    }
    private long insertar(String sql, Object... params) {
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(conn->{
            PreparedStatement ps=conn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<params.length;i++)ps.setObject(i+1,params[i]);
            return ps;
        },key);
        if(key.getKey()==null)throw new IllegalStateException("No se genero identificador");
        return key.getKey().longValue();
    }
    public List<Map<String,Object>> temas(Authentication auth) {
        long doc=docente(auth);
        return jdbc.query("""
            SELECT DISTINCT t.id_tema,t.id_area,t.nombre FROM temas_academicos t
            JOIN docente_seccion_materia d ON d.id_area=t.id_area
            JOIN secciones_escolares s ON s.id_seccion=d.id_seccion AND s.activo=1
            WHERE d.id_docente=? ORDER BY t.id_area,t.nombre
            """,(rs,n)->Map.<String,Object>of("idTema",rs.getLong(1),"idArea",rs.getInt(2),"nombre",rs.getString(3)),doc);
    }
    @Transactional
    public Map<String,Object> crear(Authentication auth, Entrada e) {
        long doc=docente(auth);
        if(e==null||e.idSeccion()==null||e.idArea()==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Selecciona seccion y materia");
        String titulo=texto(e.titulo(),180,"titulo");
        List<PreguntaNueva> nuevas=e.preguntas()==null?List.of():e.preguntas();
        List<Long> banco=e.preguntasBanco()==null?List.of():e.preguntasBanco();
        if(nuevas.size()+banco.size()<1||nuevas.size()+banco.size()>20||
            banco.stream().anyMatch(Objects::isNull)||new HashSet<>(banco).size()!=banco.size())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Incluye entre 1 y 20 preguntas diferentes");
        Integer permiso=jdbc.queryForObject("""
            SELECT COUNT(*) FROM docente_seccion_materia dsm
            JOIN secciones_escolares s ON s.id_seccion=dsm.id_seccion AND s.activo=1
            WHERE dsm.id_docente=? AND dsm.id_seccion=? AND dsm.id_area=?
            """,Integer.class,doc,e.idSeccion(),e.idArea());
        if(permiso==null||permiso!=1)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Materia o seccion no asignada");
        if(e.idTema()!=null){
            Integer tema=jdbc.queryForObject("SELECT COUNT(*) FROM temas_academicos WHERE id_tema=? AND id_area=?",Integer.class,e.idTema(),e.idArea());
            if(tema==null||tema!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Tema no pertenece a la materia");
        }
        if(e.duracionMinutos()!=null&&(e.duracionMinutos()<1||e.duracionMinutos()>180))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Duracion: entre 1 y 180 minutos");
        if(e.tiempoPreguntaSegundos()!=null&&(e.tiempoPreguntaSegundos()<10||e.tiempoPreguntaSegundos()>600))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Tiempo por pregunta: entre 10 y 600 segundos");
        String restriccion=e.restriccionSalida()==null?"NINGUNA":e.restriccionSalida();
        if(!Set.of("NINGUNA","PENALIZAR","FINALIZAR").contains(restriccion))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Restriccion de pantalla invalida");
        if(e.descripcion()!=null && e.descripcion().length()>3000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Descripcion demasiado larga");
        if(e.lectura()!=null && e.lectura().length()>20000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Lectura demasiado larga");
        String accion=Objects.requireNonNullElse(e.accionVencimiento(),"AVANZAR");
        if(!Set.of("AVANZAR","FINALIZAR").contains(accion) || (e.segundosLectura()!=null && (e.segundosLectura()<10||e.segundosLectura()>3600)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Acción o duración de lectura inválida");
        verificarImagen(doc,e.idImagenLectura());
        List<Long> ids=new ArrayList<>();
        for(Long id:banco){
            Integer c=jdbc.queryForObject("""
                SELECT COUNT(*) FROM preguntas p WHERE p.id_pregunta=? AND p.id_area=? AND p.activa=1
                AND p.codigo NOT LIKE 'EV%' AND EXISTS (SELECT 1 FROM opciones o WHERE o.id_pregunta=p.id_pregunta)
                """,Integer.class,id,e.idArea());
            if(c==null||c!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Pregunta del banco invalida");
            ids.add(id);
        }
        for(PreguntaNueva p:nuevas){
            if(p==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Pregunta vacia");
            texto(p.enunciado(),3000,"enunciado");
            if(p.puntos()<1||p.puntos()>20)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Puntos: 1 a 20");
            if(p.opciones()==null||p.opciones().size()<2||p.opciones().size()>8)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Cada pregunta necesita 2 a 8 opciones");
            if(p.opciones().stream().filter(o->o!=null&&o.correcta()).count()!=1)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Marca exactamente una respuesta correcta");
            for(OpcionNueva o:p.opciones())if(o==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Opcion vacia");
            else texto(o.texto(),600,"opcion");
            verificarImagen(doc,p.idImagen());
        }
        int total=nuevas.stream().mapToInt(PreguntaNueva::puntos).sum();
        for(Long id:banco) total+=jdbc.queryForObject("SELECT puntos FROM preguntas WHERE id_pregunta=?",Integer.class,id);
        if(total!=20)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El puntaje total debe ser 20 (actual: "+total+")");
        long evaluacion=insertar("""
            INSERT INTO evaluaciones_docente(id_docente,id_seccion,id_area,titulo,instrucciones,publicada,
                modo_formulario,duracion_minutos,tiempo_pregunta_segundos,restriccion_salida,lectura,imagen_lectura_id)
            VALUES(?,?,?,?,?,1,1,?,?,?,?,?)
            """,doc,e.idSeccion(),e.idArea(),titulo,
            e.descripcion()==null?null:e.descripcion().trim(),e.duracionMinutos(),e.tiempoPreguntaSegundos(),
            restriccion,e.lectura()==null?null:e.lectura().trim(),e.idImagenLectura());
        jdbc.update("UPDATE evaluaciones_docente SET accion_vencimiento=?,segundos_lectura=? WHERE id_evaluacion=?",accion,e.segundosLectura(),evaluacion);
        for(PreguntaNueva p:nuevas){
            String codigo="EV"+UUID.randomUUID().toString().replace("-","").substring(0,25);
            long id=insertar("""
                INSERT INTO preguntas(codigo,id_area,id_actividad,enunciado,explicacion,dificultad,puntos,activa)
                VALUES(?,?,NULL,?,NULL,'BASICO',?,1)
                """,codigo,e.idArea(),p.enunciado().trim(),p.puntos());
            if(e.idTema()!=null)jdbc.update("INSERT INTO preguntas_temas(id_pregunta,id_tema) VALUES(?,?)",id,e.idTema());
            int orden=1;
            for(OpcionNueva o:p.opciones())jdbc.update("""
                INSERT INTO opciones(id_pregunta,texto,es_correcta,orden) VALUES(?,?,?,?)
                """,id,o.texto().trim(),o.correcta()?1:0,orden++);
            if(p.idImagen()!=null)jdbc.update("""
                INSERT INTO imagenes_preguntas_evaluacion(id_pregunta,id_imagen) VALUES(?,?)
                """,id,p.idImagen());
            ids.add(id);
        }
        for(int i=0;i<ids.size();i++)jdbc.update("""
            INSERT INTO evaluacion_preguntas(id_evaluacion,id_pregunta,orden) VALUES(?,?,?)
            """,evaluacion,ids.get(i),i+1);
        return Map.of("idEvaluacion",evaluacion,"titulo",titulo,"preguntas",ids.size());
    }
    @Transactional
    public Map<String,Object> subir(Authentication auth, MultipartFile archivo) {
        long doc=docente(auth);
        if(archivo==null||archivo.isEmpty()||archivo.getSize()>2_000_000L)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"La imagen debe ocupar hasta 2 MB");
        try {
            byte[] datos=archivo.getBytes();
            String mime=archivo.getContentType();
            // Comprobar las firmas principales, no confiar solo en el Content-Type del navegador.
            boolean png=datos.length>8 && (datos[0]&255)==137 && datos[1]==80 && datos[2]==78 && datos[3]==71;
            boolean jpg=datos.length>3 && (datos[0]&255)==255 && (datos[1]&255)==216 && (datos[2]&255)==255;
            boolean webp=datos.length>12 && datos[0]=='R'&&datos[1]=='I'&&datos[2]=='F'&&datos[3]=='F' &&
                datos[8]=='W'&&datos[9]=='E'&&datos[10]=='B'&&datos[11]=='P';
            if(!(("image/png".equals(mime)&&png)||("image/jpeg".equals(mime)&&jpg)||("image/webp".equals(mime)&&webp)))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Solo PNG, JPEG o WebP validos");
            long id=insertar("INSERT INTO imagenes_evaluacion(id_docente,tipo_mime,contenido) VALUES(?,?,?)",
                doc,mime,datos);
            return Map.of("idImagen",id);
        } catch(IOException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"No se pudo leer la imagen");}
    }
    public Imagen imagen(Authentication auth,long id) {
        if(auth==null||!auth.isAuthenticated())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Inicia sesion");
        String rol=auth.getAuthorities().stream().map(a->a.getAuthority()).filter(s->s.startsWith("ROLE_")).findFirst().orElse("");
        boolean autorizado=false;
        if("ROLE_DOCENTE".equals(rol)){
            Integer n=jdbc.queryForObject("""
                SELECT COUNT(*) FROM imagenes_evaluacion im JOIN docentes d ON d.id_docente=im.id_docente
                JOIN usuarios u ON u.id_usuario=d.id_usuario
                WHERE im.id_imagen=? AND u.correo=? AND u.activo=1
                """,Integer.class,id,auth.getName());
            autorizado=n!=null&&n>0;
        }else if("ROLE_ESTUDIANTE".equals(rol)){
            Integer n=jdbc.queryForObject("""
                SELECT COUNT(*) FROM imagenes_evaluacion im
                JOIN evaluaciones_docente ev ON (ev.imagen_lectura_id=im.id_imagen OR EXISTS (
                    SELECT 1 FROM evaluacion_preguntas ep
                    JOIN imagenes_preguntas_evaluacion ip ON ip.id_pregunta=ep.id_pregunta
                    WHERE ep.id_evaluacion=ev.id_evaluacion AND ip.id_imagen=im.id_imagen))
                JOIN matriculas m ON m.id_seccion=ev.id_seccion AND m.activa=1
                JOIN estudiantes e ON e.id_estudiante=m.id_estudiante
                JOIN usuarios u ON u.id_usuario=e.id_usuario
                WHERE im.id_imagen=? AND ev.publicada=1 AND u.correo=? AND u.activo=1
                """,Integer.class,id,auth.getName());
            autorizado=n!=null&&n>0;
        }
        if(!autorizado)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Imagen no disponible");
        List<Imagen> datos=jdbc.query("SELECT tipo_mime,contenido FROM imagenes_evaluacion WHERE id_imagen=?",
            (rs,n)->new Imagen(rs.getBytes("contenido"),rs.getString("tipo_mime")),id);
        if(datos.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Imagen no encontrada");
        return datos.get(0);
    }
}
