package com.smartia.usuario.service;

import com.smartia.usuario.controller.KairosController.MensajeDTO;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class ChatPersistenteService {
    private final JdbcTemplate jdbc;
    public ChatPersistenteService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    private long estudiante(Authentication auth) {
        if(auth==null || !auth.isAuthenticated() || auth.getAuthorities().stream()
            .noneMatch(a -> "ROLE_ESTUDIANTE".equals(a.getAuthority())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo estudiantes");
        List<Long> ids=jdbc.query("""
            SELECT e.id_estudiante FROM estudiantes e
            JOIN usuarios u ON u.id_usuario=e.id_usuario
            WHERE u.correo=? AND u.rol='ESTUDIANTE' AND u.activo=1
            """,(rs,n)->rs.getLong(1),auth.getName());
        if(ids.size()!=1)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Estudiante no encontrado");
        return ids.get(0);
    }

    private void propietario(long idEstudiante,long idConversacion) {
        Integer n=jdbc.queryForObject("""
            SELECT COUNT(*) FROM conversaciones_kairos
            WHERE id_conversacion=? AND id_estudiante=?
            """,Integer.class,idConversacion,idEstudiante);
        if(n==null||n==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Conversacion no encontrada");
    }

    public List<Map<String,Object>> conversaciones(Authentication auth) {
        long e=estudiante(auth);
        return jdbc.queryForList("""
            SELECT id_conversacion AS idConversacion,titulo,
                   creada_en AS creadaEn,actualizada_en AS actualizadaEn
            FROM conversaciones_kairos WHERE id_estudiante=?
            ORDER BY actualizada_en DESC,id_conversacion DESC LIMIT 100
            """,e);
    }

    @Transactional
    public Map<String,Object> crear(Authentication auth) {
        long e=estudiante(auth);
        GeneratedKeyHolder k=new GeneratedKeyHolder();
        jdbc.update(conn->{
            PreparedStatement ps=conn.prepareStatement("INSERT INTO conversaciones_kairos(id_estudiante) VALUES(?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,e);return ps;
        },k);
        return Map.of("idConversacion",k.getKey().longValue(),"titulo","Nueva conversación");
    }

    public List<Map<String,Object>> mensajes(Authentication auth,long idConversacion) {
        propietario(estudiante(auth),idConversacion);
        List<Map<String,Object>> ultimos=jdbc.queryForList("""
            SELECT id_mensaje AS idMensaje,rol,texto,creado_en AS creadoEn
            FROM mensajes_kairos WHERE id_conversacion=? ORDER BY id_mensaje DESC LIMIT 250
            """,idConversacion);
        Collections.reverse(ultimos);
        return ultimos;
    }

    public List<MensajeDTO> ventana(Authentication auth,long idConversacion) {
        propietario(estudiante(auth),idConversacion);
        List<MensajeDTO> historico=jdbc.query("""
            SELECT rol,texto FROM mensajes_kairos WHERE id_conversacion=?
            ORDER BY id_mensaje DESC LIMIT 12
            """,(rs,n)->new MensajeDTO(rs.getString("rol"),rs.getString("texto")),idConversacion);
        Collections.reverse(historico);
        return historico;
    }

    public String turno(Authentication auth,long id,String clave){
        propietario(estudiante(auth),id);
        var r=jdbc.queryForList("SELECT respuesta FROM turnos_kairos WHERE id_conversacion=? AND solicitud=?",String.class,id,clave);
        return r.isEmpty()?null:r.get(0);
    }
    @Transactional
    public String guardarTurno(Authentication auth,long id,String clave,String pregunta,String respuesta){
        long est=estudiante(auth);
        var filas=jdbc.queryForList("SELECT id_conversacion FROM conversaciones_kairos WHERE id_conversacion=? AND id_estudiante=? FOR UPDATE",Long.class,id,est);
        if(filas.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Conversación no encontrada");
        var guardada=jdbc.queryForList("SELECT respuesta FROM turnos_kairos WHERE id_conversacion=? AND solicitud=? FOR UPDATE",String.class,id,clave);
        if(!guardada.isEmpty())return guardada.get(0);
        guardarIntercambio(auth,id,pregunta,respuesta);
        jdbc.update("INSERT INTO turnos_kairos(id_conversacion,solicitud,respuesta) VALUES(?,?,?)",id,clave,respuesta);
        return respuesta;
    }
    @Transactional
    public void guardarIntercambio(Authentication auth,long idConversacion,String pregunta,String respuesta) {
        propietario(estudiante(auth),idConversacion);
        jdbc.update("INSERT INTO mensajes_kairos(id_conversacion,rol,texto) VALUES(?,'usuario',?)",idConversacion,pregunta.trim());
        jdbc.update("INSERT INTO mensajes_kairos(id_conversacion,rol,texto) VALUES(?,'kairos',?)",idConversacion,respuesta);
        String titulo=pregunta.trim().replaceAll("\\s+"," ");
        if(titulo.length()>75)titulo=titulo.substring(0,72)+"...";
        jdbc.update("""
            UPDATE conversaciones_kairos SET
                titulo=IF(titulo='Nueva conversación',?,titulo),
                actualizada_en=CURRENT_TIMESTAMP
            WHERE id_conversacion=?
            """,titulo,idConversacion);
    }

    @Transactional
    public Map<String,String> eliminar(Authentication auth,long idConversacion) {
        long e=estudiante(auth);
        int n=jdbc.update("DELETE FROM conversaciones_kairos WHERE id_conversacion=? AND id_estudiante=?",idConversacion,e);
        if(n==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Conversacion no encontrada");
        return Map.of("estado","ELIMINADA");
    }
}
