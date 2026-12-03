package com.smartia.usuario.controller;

import com.smartia.usuario.service.EvaluacionDocenteService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/evaluaciones")
public class EvaluacionDocenteController {
    private final EvaluacionDocenteService servicio;
    public EvaluacionDocenteController(EvaluacionDocenteService servicio){this.servicio=servicio;}
    @GetMapping("/docente/banco")
    public List<Map<String,Object>> banco(Authentication auth){return servicio.banco(auth);}
    @PostMapping("/docente") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> crear(Authentication auth,@RequestBody EvaluacionDocenteService.CrearEntrada e){return servicio.crear(auth,e);}
    @GetMapping("/docente")
    public List<Map<String,Object>> docente(Authentication auth){return servicio.misEvaluaciones(auth);}
    @GetMapping("/docente/{id}/resultados")
    public List<Map<String,Object>> resultados(Authentication auth,@PathVariable long id){return servicio.resultados(auth,id);}
    @GetMapping("/estudiante")
    public List<Map<String,Object>> estudiante(Authentication auth){return servicio.evaluacionesAlumno(auth);}
    @GetMapping("/estudiante/{id}/preguntas")
    public List<EvaluacionDocenteService.PreguntaDTO> preguntas(Authentication auth,@PathVariable long id){return servicio.preguntas(auth,id);}
    @PostMapping("/estudiante/{id}/entregar")
    public Map<String,Object> entregar(Authentication auth,@PathVariable long id,@RequestBody EvaluacionDocenteService.EntregaEntrada e){return servicio.entregar(auth,id,e);}
    public record Publicacion(boolean publicada) {}
    @PutMapping("/docente/{id}/publicacion")
    public Map<String,Boolean> publicar(Authentication auth,@PathVariable long id,@RequestBody Publicacion datos){
        return servicio.publicacion(auth,id,datos.publicada());
    }
}
