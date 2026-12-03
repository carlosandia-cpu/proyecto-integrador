package com.smartia.usuario.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EscolarServiceTest {
    private Authentication rol(String rol){
        return new UsernamePasswordAuthenticationToken("test@ejemplo.local", "",List.of(new SimpleGrantedAuthority("ROLE_"+rol)));
    }
    @Test void docenteNoPuedeSolicitarMatriculaComoEstudiante(){
        JdbcTemplate jdbc=mock(JdbcTemplate.class);
        EscolarService servicio=new EscolarService(jdbc,mock(DiagnosticoService.class),mock(DocenteService.class));
        ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->
            servicio.solicitar(rol("DOCENTE"),new EscolarService.SolicitudEntrada("ABCDEFGHJK")));
        assertEquals(HttpStatus.FORBIDDEN,ex.getStatusCode());
        verifyNoInteractions(jdbc);
    }
    @Test void estudianteNoPuedeConsultarTodosLosAlumnosDelDocente(){
        JdbcTemplate jdbc=mock(JdbcTemplate.class);
        EscolarService servicio=new EscolarService(jdbc,mock(DiagnosticoService.class),mock(DocenteService.class));
        ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->servicio.estudiantesDocente(rol("ESTUDIANTE")));
        assertEquals(HttpStatus.FORBIDDEN,ex.getStatusCode());
        verifyNoInteractions(jdbc);
    }
}
