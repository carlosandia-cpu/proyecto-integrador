package com.smartia.usuario.service;

import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.Locale;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistroEstudianteService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    public RegistroEstudianteService(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc=jdbc; this.encoder=encoder;
    }
    public record Entrada(String nombre,String apellidos,String correo,String clave) {}
    private String texto(String valor,int max) {
        String s=valor==null?"":valor.trim();
        if(s.isEmpty() || s.length()>max) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Revisa los nombres y apellidos.");
        return s;
    }
    @Transactional
    public Map<String,String> registrar(Entrada e) {
        if(e==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos requeridos.");
        String nombre=texto(e.nombre(),100), apellidos=texto(e.apellidos(),120);
        String correo=e.correo()==null?"":e.correo().trim().toLowerCase(Locale.ROOT);
        if(correo.length()>180 || !correo.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Correo inválido.");
        String clave=e.clave();
        if(clave==null || clave.length()<10 || clave.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"La contraseña debe tener al menos 10 caracteres y como máximo 72 bytes.");
        String hash=encoder.encode(clave);
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                var ps=con.prepareStatement("INSERT INTO usuarios(nombre,apellidos,correo,hash_password,rol,activo) VALUES(?,?,?,?,'ESTUDIANTE',1)",Statement.RETURN_GENERATED_KEYS);
                ps.setString(1,nombre);ps.setString(2,apellidos);ps.setString(3,correo);ps.setString(4,hash);
                return ps;
            },key);
            jdbc.update("INSERT INTO estudiantes(id_usuario,grado,seccion) VALUES(?,NULL,NULL)",key.getKey().longValue());
        } catch(DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"El correo ya está registrado.");
        }
        return Map.of("estado","CREADA","mensaje","Cuenta creada. Ya puedes iniciar sesión.");
    }
}
