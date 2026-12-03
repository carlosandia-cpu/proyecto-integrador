package com.smartia.usuario.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Habilitar una sola vez con SMARTIA_BOOTSTRAP_ADMIN_ENABLED=true.
 * No registra claves en archivos, SQL de ejemplo ni logs.
 */
@Component
@ConditionalOnProperty(name="smartia.bootstrap.admin.enabled",havingValue="true")
public class AdminBootstrap implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    public AdminBootstrap(JdbcTemplate jdbc, PasswordEncoder encoder){this.jdbc=jdbc;this.encoder=encoder;}
    @Override public void run(ApplicationArguments args){
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE rol='ADMIN'",Integer.class);
        if(count!=null && count>0){
            System.out.println("SmartIA: ya existe una cuenta ADMIN; bootstrap omitido.");
            return;
        }
        String correo=System.getenv("SMARTIA_ADMIN_EMAIL");
        String clave=System.getenv("SMARTIA_ADMIN_PASSWORD");
        if(correo==null || correo.isBlank() || clave==null || clave.length()<12 || clave.length()>72)
            throw new IllegalStateException("Bootstrap: configura email y contraseña fuerte (12-72 caracteres) en variables de entorno");
        Integer existe=jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE correo=?",Integer.class,correo.trim().toLowerCase(Locale.ROOT));
        if(existe!=null && existe>0)throw new IllegalStateException("Bootstrap: ese email ya esta registrado");
        jdbc.update("INSERT INTO usuarios(nombre,apellidos,correo,hash_password,rol,activo) VALUES (?,?,?,?,'ADMIN',1)",
            "Administrador","SmartIA",correo.trim().toLowerCase(Locale.ROOT),encoder.encode(clave));
        System.out.println("SmartIA: cuenta administradora inicial creada; desactiva SMARTIA_BOOTSTRAP_ADMIN_ENABLED.");
    }
}
