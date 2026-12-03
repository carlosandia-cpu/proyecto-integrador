package com.smartia.usuario.controller;

import com.smartia.usuario.service.FormularioDocenteService;
import com.smartia.usuario.service.ControlEvaluacionDocenteService;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

@RestController
@RequestMapping("/api/evaluaciones")
public class FormularioDocenteController {
    private final FormularioDocenteService formularios;
    private final ControlEvaluacionDocenteService control;
    public FormularioDocenteController(FormularioDocenteService formularios,ControlEvaluacionDocenteService control){
        this.formularios=formularios;this.control=control;
    }
    @GetMapping("/docente/temas")
    public java.util.List<Map<String,Object>> temas(Authentication auth){return formularios.temas(auth);}
    @PostMapping("/docente/formulario") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> crear(Authentication auth,@RequestBody FormularioDocenteService.Entrada entrada){
        return formularios.crear(auth,entrada);
    }
    @PostMapping(value="/docente/imagenes",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String,Object> imagen(Authentication auth,@RequestParam("archivo") MultipartFile archivo){
        return formularios.subir(auth,archivo);
    }
    @GetMapping("/imagenes/{id}")
    public ResponseEntity<byte[]> verImagen(Authentication auth,@PathVariable("id") long id){
        var img=formularios.imagen(auth,id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(img.mime()))
            .header(HttpHeaders.CACHE_CONTROL,"private, no-store")
            .header("X-Content-Type-Options","nosniff").body(img.bytes());
    }
    @GetMapping("/estudiante/{id}/estado")
    public Map<String,Object> estado(Authentication auth,@PathVariable("id") long id){return control.estado(auth,id);}
    @PostMapping("/estudiante/{id}/iniciar")
    public Map<String,Object> iniciar(Authentication auth,@PathVariable("id") long id){return control.iniciar(auth,id);}
    @PostMapping("/estudiante/{id}/continuar")
    public Map<String,Object> continuar(Authentication auth,@PathVariable("id") long id){return control.continuar(auth,id);}
    @PostMapping("/estudiante/{id}/responder")
    public Map<String,Object> responder(Authentication auth,@PathVariable("id") long id,
               @RequestBody ControlEvaluacionDocenteService.Respuesta respuesta){return control.responder(auth,id,respuesta);}
    @PostMapping("/estudiante/{id}/omitir")
    public Map<String,Object> omitir(Authentication auth,@PathVariable("id") long id){return control.omitir(auth,id);}
    @PostMapping("/estudiante/{id}/penalizar")
    public Map<String,Object> penalizar(Authentication auth,@PathVariable("id") long id,@RequestParam("indice") int indice,@RequestParam("etapa") String etapa){return control.penalizar(auth,id,indice,etapa);}
    @PostMapping("/estudiante/{id}/finalizar")
    public Map<String,Object> finalizar(Authentication auth,@PathVariable("id") long id){return control.finalizar(auth,id);}
}
