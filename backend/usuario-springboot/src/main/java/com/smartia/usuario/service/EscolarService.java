package com.smartia.usuario.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Registro y seguimiento escolar. Los IDs se resuelven con Authentication,
 * nunca a partir de parámetros proporcionados por el cliente.
 */
@Service
public class EscolarService {
    private final JdbcTemplate jdbc;
    private final DiagnosticoService diagnostico;
    private final DocenteService docente;

    public EscolarService(JdbcTemplate jdbc, DiagnosticoService diagnostico, DocenteService docente) {
        this.jdbc = jdbc;
        this.diagnostico = diagnostico;
        this.docente = docente;
    }

    private long identificar(Authentication auth, String rol, String tabla, String columna) {
        if (auth == null || !auth.isAuthenticated() ||
                auth.getAuthorities().stream().noneMatch(a -> ("ROLE_" + rol).equals(a.getAuthority()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso no autorizado");
        }
        // Los nombres de tabla/columna se construyen UNICAMENTE con constantes internas.
        List<Long> ids = jdbc.query("SELECT t." + columna + " AS id FROM " + tabla +
                " t JOIN usuarios u ON u.id_usuario = t.id_usuario " +
                "WHERE u.correo=? AND u.rol=? AND u.activo=1",
                (rs, n) -> rs.getLong("id"), auth.getName(), rol);
        if (ids.size() != 1) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Perfil no encontrado");
        return ids.get(0);
    }

    private long estudiante(Authentication auth) {
        return identificar(auth, "ESTUDIANTE", "estudiantes", "id_estudiante");
    }

    private long docente(Authentication auth) {
        return identificar(auth, "DOCENTE", "docentes", "id_docente");
    }

    private void accesoSeccion(long idDocente, long idSeccion) {
        Integer total = jdbc.queryForObject("""
            SELECT COUNT(*) FROM docente_seccion_materia dsm
            JOIN secciones_escolares s ON s.id_seccion=dsm.id_seccion
            JOIN instituciones i ON i.id_institucion=s.id_institucion
            WHERE dsm.id_docente=? AND dsm.id_seccion=? AND s.activo=1 AND i.activo=1
            """, Integer.class, idDocente, idSeccion);
        if (total == null || total == 0) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes esa seccion asignada");
    }

    public record SolicitudEntrada(String codigoInvitacion) {}
    public record ResolverSolicitud(boolean aprobar) {}

    @Transactional
    public Map<String, String> solicitar(Authentication auth, SolicitudEntrada solicitud) {
        long idEstudiante = estudiante(auth);
        String codigo = solicitud == null ? "" : solicitud.codigoInvitacion();
        if (codigo == null || !codigo.trim().matches("[A-Za-z0-9]{8,16}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Codigo invalido");
        }
        List<Long> secciones = jdbc.query("""
            SELECT s.id_seccion FROM secciones_escolares s
            JOIN instituciones i ON i.id_institucion=s.id_institucion
            WHERE s.codigo_invitacion=? AND s.activo=1 AND i.activo=1
            """, (rs,n) -> rs.getLong(1), codigo.trim().toUpperCase());
        if (secciones.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Codigo de seccion no encontrado");
        long sec = secciones.get(0);
        Integer inscrito = jdbc.queryForObject("SELECT COUNT(*) FROM matriculas WHERE id_seccion=? AND id_estudiante=? AND activa=1",
                Integer.class, sec, idEstudiante);
        if (inscrito != null && inscrito > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya estas matriculado");
        jdbc.update("""
            INSERT INTO solicitudes_matricula(id_seccion,id_estudiante,estado)
            VALUES (?,?,'PENDIENTE')
            ON DUPLICATE KEY UPDATE
                estado='PENDIENTE', solicitada_en=NOW(),
                resuelta_en=NULL, resuelta_por=NULL
            """, sec, idEstudiante);
        return Map.of("estado", "PENDIENTE", "mensaje", "Solicitud enviada. Espera la aprobacion del docente.");
    }

    public List<Map<String,Object>> misSolicitudes(Authentication auth) {
        long id = estudiante(auth);
        return jdbc.queryForList("""
            SELECT sm.id_solicitud AS idSolicitud, i.nombre AS institucion,
                   s.nivel, s.grado, s.letra, s.anio, sm.estado, sm.solicitada_en AS fecha
            FROM solicitudes_matricula sm
            JOIN secciones_escolares s ON s.id_seccion=sm.id_seccion
            JOIN instituciones i ON i.id_institucion=s.id_institucion
            WHERE sm.id_estudiante=? ORDER BY sm.solicitada_en DESC
            """, id);
    }

    public List<Map<String,Object>> misSecciones(Authentication auth) {
        long id = estudiante(auth);
        return jdbc.queryForList("""
            SELECT s.id_seccion AS idSeccion, i.nombre AS institucion,
                   s.nivel,s.grado,s.letra,s.anio
            FROM matriculas m JOIN secciones_escolares s ON s.id_seccion=m.id_seccion
            JOIN instituciones i ON i.id_institucion=s.id_institucion
            WHERE m.id_estudiante=? AND m.activa=1 AND s.activo=1
            ORDER BY s.anio DESC, i.nombre
            """, id);
    }

    public List<Map<String,Object>> seccionesDocente(Authentication auth) {
        long id = docente(auth);
        return jdbc.queryForList("""
            SELECT s.id_seccion AS idSeccion, i.nombre AS institucion,
                   s.nivel,s.grado,s.letra,s.anio,s.codigo_invitacion AS codigoInvitacion,
                   GROUP_CONCAT(DISTINCT a.nombre ORDER BY a.nombre SEPARATOR ', ') AS materias,
                   (SELECT COUNT(*) FROM solicitudes_matricula sm WHERE sm.id_seccion=s.id_seccion AND sm.estado='PENDIENTE') AS pendientes,
                   (SELECT COUNT(*) FROM matriculas m WHERE m.id_seccion=s.id_seccion AND m.activa=1) AS matriculados
            FROM docente_seccion_materia dsm
            JOIN secciones_escolares s ON s.id_seccion=dsm.id_seccion
            JOIN instituciones i ON i.id_institucion=s.id_institucion
            JOIN areas a ON a.id_area=dsm.id_area
            WHERE dsm.id_docente=? AND s.activo=1 AND i.activo=1
            GROUP BY s.id_seccion, i.nombre,s.nivel,s.grado,s.letra,s.anio,s.codigo_invitacion
            ORDER BY s.anio DESC,i.nombre,s.grado,s.letra
            """, id);
    }

    public List<Map<String,Object>> solicitudesSeccion(Authentication auth, long idSeccion) {
        long idDocente = docente(auth);
        accesoSeccion(idDocente, idSeccion);
        return jdbc.queryForList("""
            SELECT sm.id_solicitud AS idSolicitud, sm.id_estudiante AS idEstudiante,
                   u.nombre, u.apellidos, sm.estado, sm.solicitada_en AS fecha
            FROM solicitudes_matricula sm
            JOIN estudiantes e ON e.id_estudiante=sm.id_estudiante
            JOIN usuarios u ON u.id_usuario=e.id_usuario
            WHERE sm.id_seccion=? ORDER BY sm.solicitada_en DESC
            """,idSeccion);
    }

    public List<Map<String,Object>> estudiantesSeccion(Authentication auth, long idSeccion) {
        long idDocente = docente(auth);
        accesoSeccion(idDocente, idSeccion);
        return jdbc.queryForList("""
            SELECT e.id_estudiante AS idEstudiante, u.nombre, u.apellidos,
                   u.correo, m.aprobada_en AS fechaMatricula
            FROM matriculas m
            JOIN estudiantes e ON e.id_estudiante=m.id_estudiante
            JOIN usuarios u ON u.id_usuario=e.id_usuario
            WHERE m.id_seccion=? AND m.activa=1 AND u.activo=1
            ORDER BY u.apellidos,u.nombre
            """,idSeccion);
    }

    @Transactional
    public Map<String,String> resolver(Authentication auth, long idSolicitud, ResolverSolicitud resolucion) {
        long idDocente = docente(auth);
        if (resolucion == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Decision requerida");
        List<Map<String,Object>> filas = jdbc.queryForList("""
            SELECT sm.id_seccion,sm.id_estudiante,sm.estado,s.anio
            FROM solicitudes_matricula sm
            JOIN secciones_escolares s ON s.id_seccion=sm.id_seccion
            WHERE sm.id_solicitud=? FOR UPDATE
            """,idSolicitud);
        if (filas.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Solicitud no encontrada");
        Map<String,Object> fila=filas.get(0);
        long sec=((Number)fila.get("id_seccion")).longValue();
        long est=((Number)fila.get("id_estudiante")).longValue();
        accesoSeccion(idDocente,sec);
        if (!"PENDIENTE".equals(fila.get("estado")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Solicitud ya resuelta");
        if (resolucion.aprobar()) {
            // Bloquear la fila del alumno serializa aprobaciones concurrentes.
            jdbc.queryForObject("SELECT id_estudiante FROM estudiantes WHERE id_estudiante=? FOR UPDATE", Long.class, est);
            // Una sola seccion activa por estudiante y anio escolar.
            Integer conflicto=jdbc.queryForObject("""
                SELECT COUNT(*) FROM matriculas m
                JOIN secciones_escolares s ON s.id_seccion=m.id_seccion
                WHERE m.id_estudiante=? AND m.activa=1 AND s.anio=? AND s.id_seccion<>?
                """,Integer.class,est,((Number)fila.get("anio")).intValue(),sec);
            if (conflicto!=null && conflicto>0)
                throw new ResponseStatusException(HttpStatus.CONFLICT,"El estudiante ya esta matriculado en otra seccion ese anio");
            jdbc.update("""
                INSERT INTO matriculas(id_seccion,id_estudiante,activa)
                VALUES(?,?,1) ON DUPLICATE KEY UPDATE activa=1
                """,sec,est);
            // El grado y la sección referencial proceden de la matrícula aprobada.
            jdbc.update("""
                UPDATE estudiantes e JOIN secciones_escolares s ON s.id_seccion=?
                SET e.grado=s.grado,e.seccion=s.letra WHERE e.id_estudiante=?
                """,sec,est);
            // Compatibilidad con el seguimiento docente HU-08/HU-09 existente.
            // La relación docente-estudiante se revisará para admitir bajas de matrícula.
            jdbc.update("""
                INSERT IGNORE INTO docente_estudiante(id_docente,id_estudiante)
                SELECT DISTINCT dsm.id_docente,?
                FROM docente_seccion_materia dsm WHERE dsm.id_seccion=?
                """,est,sec);
        }
        jdbc.update("""
            UPDATE solicitudes_matricula SET estado=?,resuelta_en=NOW(),resuelta_por=? WHERE id_solicitud=?
            """,resolucion.aprobar()?"APROBADA":"RECHAZADA",idDocente,idSolicitud);
        return Map.of("estado",resolucion.aprobar()?"APROBADA":"RECHAZADA");
    }

    public List<Map<String,Object>> estudiantesDocente(Authentication auth) {
        long id=docente(auth);
        return jdbc.queryForList("""
            SELECT DISTINCT e.id_estudiante AS idEstudiante, u.nombre,u.apellidos,
                e.grado,e.seccion FROM docente_estudiante de
            JOIN estudiantes e ON e.id_estudiante=de.id_estudiante
            JOIN usuarios u ON u.id_usuario=e.id_usuario
            WHERE de.id_docente=? AND u.activo=1 ORDER BY u.apellidos,u.nombre
            """,id);
    }

    public DiagnosticoService.DiagnosticoDTO diagnosticoDocente(Authentication auth, long idEstudiante) {
        long id=docente(auth);
        verificarAlumno(id,idEstudiante);
        return diagnostico.obtenerDiagnostico(idEstudiante);
    }

    public List<DocenteService.HistorialDTO> historialDocente(Authentication auth,long idEstudiante) {
        long id=docente(auth);
        verificarAlumno(id,idEstudiante);
        return docente.historialCompleto(id,idEstudiante);
    }

    public Map<String,Object> pagina(Authentication auth,long est,int pagina,String filtro,String tipo,
            java.time.LocalDate desde,java.time.LocalDate hasta) {
        long doc=docente(auth);
        verificarAlumno(doc,est);
        if(pagina<0 || pagina>1000000 || filtro.length()>180 || (desde!=null && hasta!=null && desde.isAfter(hasta)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Filtros de historial inválidos");
        String fuentes="""
            FROM (
              SELECT ia.id_intento_actividad idIntento,'PRACTICA' tipo,a.titulo actividad,ia.puntaje_obtenido puntaje,ia.fin_en fechaFinalizacion
              FROM intentos_actividad ia JOIN actividades a USING(id_actividad) WHERE ia.id_estudiante=? AND ia.estado='FINALIZADO'
              UNION ALL SELECT ic.id_intento,'CONCURSO',c.titulo,ic.puntaje_obtenido,ic.fin_en
              FROM intentos_concurso ic JOIN concursos c USING(id_concurso) WHERE ic.id_estudiante=? AND ic.estado='FINALIZADO'
              UNION ALL SELECT ie.id_intento,'EVALUACION',ev.titulo,ie.puntaje_obtenido,ie.finalizada_en
              FROM intentos_evaluacion ie JOIN evaluaciones_docente ev USING(id_evaluacion)
              WHERE ie.id_estudiante=? AND ev.id_docente=?
            ) h WHERE LOCATE(?,actividad)>0 AND (?='' OR tipo=?) AND (? IS NULL OR fechaFinalizacion>=?)
              AND (? IS NULL OR fechaFinalizacion<DATE_ADD(?,INTERVAL 1 DAY))
            """;
        Object[] args={est,est,est,doc,filtro,tipo,tipo,desde,desde,hasta,hasta};
        Integer total=jdbc.queryForObject("SELECT COUNT(*) "+fuentes,Integer.class,args);
        var lista=jdbc.queryForList("SELECT * "+fuentes+" ORDER BY fechaFinalizacion DESC,tipo,idIntento DESC LIMIT 5 OFFSET "+((long)pagina*5),args);
        return Map.of("filas",lista,"total",total);
    }
    private void verificarAlumno(long doc,long est) {
        Integer asignado=jdbc.queryForObject("""
            SELECT COUNT(*) FROM docente_estudiante
            WHERE id_docente=? AND id_estudiante=?
            """,Integer.class,doc,est);
        if (asignado==null || asignado==0)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Estudiante no asignado al docente");
    }
}
