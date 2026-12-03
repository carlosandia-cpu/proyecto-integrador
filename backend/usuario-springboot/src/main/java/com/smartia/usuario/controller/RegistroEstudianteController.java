package com.smartia.usuario.controller;

import java.util.Map;
import com.smartia.usuario.service.RegistroEstudianteService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
public class RegistroEstudianteController {
    private final RegistroEstudianteService registro;
    public RegistroEstudianteController(RegistroEstudianteService registro) {this.registro=registro;}
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> registrar(@RequestBody RegistroEstudianteService.Entrada entrada) {
        return registro.registrar(entrada);
    }
}
