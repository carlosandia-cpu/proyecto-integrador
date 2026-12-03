package com.smartia.usuario.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdministracionServiceTest {
    private Authentication rol(String rol){
        return new UsernamePasswordAuthenticationToken("usuario@ejemplo.local", "",List.of(new SimpleGrantedAuthority("ROLE_"+rol)));
    }
    @Test void docenteNoPuedeGestionarColegio() {
        JdbcTemplate jdbc=mock(JdbcTemplate.class);
        AdministracionService servicio=new AdministracionService(jdbc,mock(PasswordEncoder.class));
        ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->
            servicio.crearInstitucion(rol("DOCENTE"),new AdministracionService.InstitucionEntrada("TEST001","Colegio Test")));
        assertEquals(HttpStatus.FORBIDDEN,ex.getStatusCode());
        verifyNoInteractions(jdbc);
    }
    @Test void administradorNoPuedeCrearCuentaConClaveDebil() {
        JdbcTemplate jdbc=mock(JdbcTemplate.class);
        AdministracionService servicio=new AdministracionService(jdbc,mock(PasswordEncoder.class));
        var datos=new AdministracionService.UsuarioEntrada("Ana","Ramirez","ana@example.com","123","DOCENTE",null,null);
        ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->servicio.crearUsuario(rol("ADMIN"),datos));
        assertEquals(HttpStatus.BAD_REQUEST,ex.getStatusCode());
        verifyNoInteractions(jdbc);
    }
    @Test void estudianteNoPuedeCrearSeccion() {
        JdbcTemplate jdbc=mock(JdbcTemplate.class);
        AdministracionService servicio=new AdministracionService(jdbc,mock(PasswordEncoder.class));
        var datos=new AdministracionService.SeccionEntrada(1L,"PRIMARIA",2,"A",2026);
        ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->servicio.crearSeccion(rol("ESTUDIANTE"),datos));
        assertEquals(HttpStatus.FORBIDDEN,ex.getStatusCode());
    }
}
