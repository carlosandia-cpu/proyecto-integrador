package com.smartia.usuario.controller;

import com.smartia.usuario.service.AccesoEstudianteService;
import com.smartia.usuario.service.ControlPreguntaConcursoService;
import com.smartia.usuario.service.ControlPreguntaConcursoService.ControlDTO;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/intentos")
public class ControlPreguntaConcursoController {
    private final ControlPreguntaConcursoService servicio;
    private final AccesoEstudianteService acceso;
    public ControlPreguntaConcursoController(ControlPreguntaConcursoService servicio, AccesoEstudianteService acceso) {
        this.servicio=servicio; this.acceso=acceso;
    }
    public record Respuesta(Long idPregunta,Long idOpcion) {}
    @GetMapping("/{id}/control")
    public ControlDTO estado(@PathVariable Long id, Authentication auth) {
        acceso.verificarIntentoConcurso(auth,id);
        return servicio.estado(id);
    }
    @PostMapping("/{id}/control/iniciar")
    public ControlDTO iniciar(@PathVariable Long id, Authentication auth) {
        acceso.verificarIntentoConcurso(auth,id);
        return servicio.iniciarSiguiente(id);
    }
    @PostMapping("/{id}/control/{preguntaId}/responder")
    public ControlDTO responder(@PathVariable Long id,@PathVariable Long preguntaId,
                                @RequestBody Respuesta r,Authentication auth) {
        acceso.verificarIntentoConcurso(auth,id);
        if(r==null||r.idPregunta()==null||r.idOpcion()==null||!preguntaId.equals(r.idPregunta()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Respuesta invalida");
        return servicio.responder(id,preguntaId,r.idOpcion());
    }
    @PostMapping("/{id}/control/{preguntaId}/penalizar")
    public ControlDTO penalizar(@PathVariable Long id,@PathVariable Long preguntaId,Authentication auth) {
        acceso.verificarIntentoConcurso(auth,id);
        return servicio.penalizar(id,preguntaId);
    }
}
