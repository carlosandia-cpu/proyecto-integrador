package com.smartia.usuario.controller;

import com.smartia.usuario.service.AdministracionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdministracionController {
    private final AdministracionService servicio;
    public AdministracionController(AdministracionService servicio){this.servicio=servicio;}

    @GetMapping("/resumen")
    public Map<String,Object> resumen(Authentication auth){return servicio.resumen(auth);}
    @GetMapping("/instituciones")
    public List<Map<String,Object>> instituciones(Authentication auth){return servicio.instituciones(auth);}
    @PostMapping("/instituciones") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> institucion(Authentication auth,@RequestBody AdministracionService.InstitucionEntrada e){return servicio.crearInstitucion(auth,e);}
    @GetMapping("/secciones")
    public List<Map<String,Object>> secciones(Authentication auth){return servicio.secciones(auth);}
    @PostMapping("/secciones") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> seccion(Authentication auth,@RequestBody AdministracionService.SeccionEntrada e){return servicio.crearSeccion(auth,e);}
    @GetMapping("/docentes")
    public List<Map<String,Object>> docentes(Authentication auth){return servicio.docentes(auth);}
    @GetMapping("/materias")
    public List<Map<String,Object>> materias(Authentication auth){return servicio.materias(auth);}
    @GetMapping("/asignaciones")
    public List<Map<String,Object>> asignaciones(Authentication auth){return servicio.asignaciones(auth);}
    @PostMapping("/asignaciones") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> asignacion(Authentication auth,@RequestBody AdministracionService.AsignacionEntrada e){return servicio.asignar(auth,e);}
    @PostMapping("/usuarios") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> usuario(Authentication auth,@RequestBody AdministracionService.UsuarioEntrada e){return servicio.crearUsuario(auth,e);}
}
