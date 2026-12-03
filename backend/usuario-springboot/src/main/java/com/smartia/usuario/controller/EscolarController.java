package com.smartia.usuario.controller;

import com.smartia.usuario.service.EscolarService;
import com.smartia.usuario.service.DiagnosticoService;
import com.smartia.usuario.service.DocenteService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/escuela")
public class EscolarController {
    private final EscolarService servicio;
    public EscolarController(EscolarService servicio){this.servicio=servicio;}

    @PostMapping("/solicitudes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> solicitar(Authentication auth,@RequestBody EscolarService.SolicitudEntrada e){
        return servicio.solicitar(auth,e);
    }
    @GetMapping("/mis-solicitudes")
    public List<Map<String,Object>> misSolicitudes(Authentication auth){return servicio.misSolicitudes(auth);}
    @GetMapping("/mis-secciones")
    public List<Map<String,Object>> misSecciones(Authentication auth){return servicio.misSecciones(auth);}
    @GetMapping("/docente/secciones")
    public List<Map<String,Object>> secciones(Authentication auth){return servicio.seccionesDocente(auth);}
    @GetMapping("/docente/estudiantes")
    public List<Map<String,Object>> alumnos(Authentication auth){return servicio.estudiantesDocente(auth);}
    @GetMapping("/docente/secciones/{idSeccion}/solicitudes")
    public List<Map<String,Object>> solicitudes(Authentication auth,@PathVariable long idSeccion){
        return servicio.solicitudesSeccion(auth,idSeccion);
    }
    @GetMapping("/docente/secciones/{idSeccion}/estudiantes")
    public List<Map<String,Object>> alumnosSeccion(Authentication auth,@PathVariable long idSeccion){
        return servicio.estudiantesSeccion(auth,idSeccion);
    }
    @PostMapping("/docente/solicitudes/{idSolicitud}/resolver")
    public Map<String,String> resolver(Authentication auth,@PathVariable long idSolicitud,
                                      @RequestBody EscolarService.ResolverSolicitud d){
        return servicio.resolver(auth,idSolicitud,d);
    }
    @GetMapping("/docente/estudiantes/{idEstudiante}/diagnostico")
    public DiagnosticoService.DiagnosticoDTO diagnostico(Authentication auth,@PathVariable long idEstudiante){
        return servicio.diagnosticoDocente(auth,idEstudiante);
    }
    @GetMapping("/docente/estudiantes/{idEstudiante}/historial")
    public List<DocenteService.HistorialDTO> historial(Authentication auth,@PathVariable long idEstudiante){
        return servicio.historialDocente(auth,idEstudiante);
    }
    @GetMapping("/docente/estudiantes/{id}/historial/pagina")
    public Map<String,Object> pagina(Authentication auth,@PathVariable long id,@RequestParam(defaultValue="0") int pagina,
        @RequestParam(defaultValue="") String filtro,@RequestParam(defaultValue="") String tipo,
        @RequestParam(required=false) java.time.LocalDate desde,@RequestParam(required=false) java.time.LocalDate hasta){
        return servicio.pagina(auth,id,pagina,filtro,tipo,desde,hasta);
    }
}
