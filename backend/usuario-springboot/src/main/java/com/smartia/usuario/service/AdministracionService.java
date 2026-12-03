package com.smartia.usuario.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdministracionService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final SecureRandom random = new SecureRandom();
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public AdministracionService(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc=jdbc;
        this.encoder=encoder;
    }

    public void autorizar(Authentication auth) {
        if (auth==null || !auth.isAuthenticated() ||
            auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo administradores");
    }

    public record InstitucionEntrada(String codigo,String nombre) {}
    public record SeccionEntrada(Long idInstitucion,String nivel,Integer grado,String letra,Integer anio) {}
    public record AsignacionEntrada(Long idDocente,Long idSeccion,Integer idArea) {}
    public record UsuarioEntrada(String nombre,String apellidos,String correo,String password,String rol,Integer grado,String seccion) {}

    public List<Map<String,Object>> instituciones(Authentication auth) {
        autorizar(auth);
        return jdbc.queryForList("SELECT id_institucion AS idInstitucion,codigo,nombre,activo FROM instituciones ORDER BY nombre");
    }

    public List<Map<String,Object>> secciones(Authentication auth) {
        autorizar(auth);
        return jdbc.queryForList("""
            SELECT s.id_seccion AS idSeccion,s.id_institucion AS idInstitucion,
                   i.nombre AS institucion,s.nivel,s.grado,s.letra,s.anio,
                   s.codigo_invitacion AS codigoInvitacion,s.activo
            FROM secciones_escolares s JOIN instituciones i ON i.id_institucion=s.id_institucion
            ORDER BY s.anio DESC,i.nombre,s.grado,s.letra
            """);
    }

    public List<Map<String,Object>> docentes(Authentication auth) {
        autorizar(auth);
        return jdbc.queryForList("""
            SELECT d.id_docente AS idDocente,u.nombre,u.apellidos,u.correo,d.especialidad,u.activo
            FROM docentes d JOIN usuarios u ON u.id_usuario=d.id_usuario ORDER BY u.apellidos,u.nombre
            """);
    }

    public List<Map<String,Object>> materias(Authentication auth) {
        autorizar(auth);
        return jdbc.queryForList("SELECT id_area AS idArea,codigo,nombre FROM areas ORDER BY nombre");
    }

    public List<Map<String,Object>> asignaciones(Authentication auth) {
        autorizar(auth);
        return jdbc.queryForList("""
            SELECT dsm.id_docente AS idDocente,dsm.id_seccion AS idSeccion,
                dsm.id_area AS idArea, CONCAT(u.nombre,' ',u.apellidos) AS docente,
                a.nombre AS materia
            FROM docente_seccion_materia dsm JOIN docentes d ON d.id_docente=dsm.id_docente
            JOIN usuarios u ON u.id_usuario=d.id_usuario JOIN areas a ON a.id_area=dsm.id_area
            ORDER BY dsm.id_seccion,a.nombre
            """);
    }

    @Transactional
    public Map<String,Object> crearInstitucion(Authentication auth, InstitucionEntrada e) {
        autorizar(auth);
        String codigo=e==null || e.codigo()==null?"":e.codigo().trim().toUpperCase(Locale.ROOT);
        String nombre=e==null || e.nombre()==null?"":e.nombre().trim();
        if (!codigo.matches("[A-Z0-9_]{3,24}") || nombre.length()<3 || nombre.length()>180)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Codigo (3-24) y nombre (3-180) requeridos");
        try {
            jdbc.update("INSERT INTO instituciones(codigo,nombre) VALUES (?,?)",codigo,nombre);
        } catch(DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Ya existe ese codigo de institucion");
        }
        return Map.of("codigo",codigo,"nombre",nombre);
    }

    private String nuevoCodigo() {
        StringBuilder codigo=new StringBuilder();
        for(int i=0;i<10;i++) codigo.append(ALFABETO.charAt(random.nextInt(ALFABETO.length())));
        return codigo.toString();
    }

    @Transactional
    public Map<String,Object> crearSeccion(Authentication auth, SeccionEntrada e) {
        autorizar(auth);
        if (e==null || e.idInstitucion()==null || e.nivel()==null || e.grado()==null || e.anio()==null || e.letra()==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos obligatorios incompletos");
        String nivel=e.nivel().trim().toUpperCase(Locale.ROOT);
        String letra=e.letra().trim().toUpperCase(Locale.ROOT);
        if (!(nivel.equals("PRIMARIA") || nivel.equals("SECUNDARIA")) ||
            e.grado()<1 || e.grado()>(nivel.equals("PRIMARIA")?6:5) ||
            !letra.matches("[A-Z0-9]{1,10}") || e.anio()<2020 || e.anio()>2100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Nivel, grado, seccion o anio invalidos");
        Integer existe=jdbc.queryForObject("SELECT COUNT(*) FROM instituciones WHERE id_institucion=? AND activo=1",
                Integer.class,e.idInstitucion());
        if (existe==null || existe==0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Institucion no encontrada");
        String codigo=nuevoCodigo();
        try {
            jdbc.update("""
                INSERT INTO secciones_escolares(id_institucion,nivel,grado,letra,anio,codigo_invitacion)
                VALUES (?,?,?,?,?,?)
                """,e.idInstitucion(),nivel,e.grado(),letra,e.anio(),codigo);
        }catch(DataIntegrityViolationException ex){
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Seccion duplicada; si el codigo colisiono, reintenta");
        }
        return Map.of("codigoInvitacion",codigo,"institucion",e.idInstitucion(),"nivel",nivel,"grado",e.grado(),"letra",letra,"anio",e.anio());
    }

    @Transactional
    public Map<String,String> asignar(Authentication auth, AsignacionEntrada e) {
        autorizar(auth);
        if(e==null || e.idDocente()==null || e.idSeccion()==null || e.idArea()==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos incompletos");
        try {
            jdbc.update("INSERT INTO docente_seccion_materia(id_docente,id_seccion,id_area) VALUES(?,?,?) ON DUPLICATE KEY UPDATE asignado_en=asignado_en",
                    e.idDocente(),e.idSeccion(),e.idArea());
            // La asignación retroactiva da acceso a alumnos ya matriculados en esa sección.
            jdbc.update("""
                INSERT IGNORE INTO docente_estudiante(id_docente,id_estudiante)
                SELECT ?,m.id_estudiante FROM matriculas m WHERE m.id_seccion=? AND m.activa=1
                """,e.idDocente(),e.idSeccion());
        }catch(DataIntegrityViolationException ex){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Docente, seccion o materia no existe");
        }
        return Map.of("estado","ASIGNADO");
    }

    public Map<String,Object> resumen(Authentication auth) {
        autorizar(auth);
        return Map.of(
            "instituciones",jdbc.queryForObject("SELECT COUNT(*) FROM instituciones",Integer.class),
            "secciones",jdbc.queryForObject("SELECT COUNT(*) FROM secciones_escolares",Integer.class),
            "docentes",jdbc.queryForObject("SELECT COUNT(*) FROM docentes",Integer.class),
            "estudiantes",jdbc.queryForObject("SELECT COUNT(*) FROM estudiantes",Integer.class),
            "solicitudesPendientes",jdbc.queryForObject("SELECT COUNT(*) FROM solicitudes_matricula WHERE estado='PENDIENTE'",Integer.class)
        );
    }

    @Transactional
    public Map<String,Object> crearUsuario(Authentication auth, UsuarioEntrada e) {
        autorizar(auth);
        if(e==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos incompletos");
        String nombre=e.nombre()==null?"":e.nombre().trim();
        String apellidos=e.apellidos()==null?"":e.apellidos().trim();
        String correo=e.correo()==null?"":e.correo().trim().toLowerCase(Locale.ROOT);
        String rol=e.rol()==null?"":e.rol().trim().toUpperCase(Locale.ROOT);
        if(nombre.length()<2 || nombre.length()>100 || apellidos.length()<2 || apellidos.length()>120 ||
                !correo.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || correo.length()>180 ||
                e.password()==null || e.password().length()<10 || e.password().length()>72 ||
                !rol.equals("DOCENTE"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos invalidos; clave de 10 a 72 caracteres, rol docente");
        GeneratedKeyHolder holder=new GeneratedKeyHolder();
        try {
            jdbc.update(conn -> {
                PreparedStatement ps=conn.prepareStatement("""
                    INSERT INTO usuarios(nombre,apellidos,correo,hash_password,rol,activo)
                    VALUES (?,?,?,?,?,1)
                    """,Statement.RETURN_GENERATED_KEYS);
                ps.setString(1,nombre); ps.setString(2,apellidos); ps.setString(3,correo);
                ps.setString(4,encoder.encode(e.password())); ps.setString(5,rol);
                return ps;
            },holder);
            long id=holder.getKey().longValue();
            jdbc.update("INSERT INTO docentes(id_usuario) VALUES(?)",id);
            return Map.of("idUsuario",id,"rol",rol,"correo",correo);
        }catch(DataIntegrityViolationException ex){
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Correo ya registrado u otros datos duplicados");
        }
    }
}
