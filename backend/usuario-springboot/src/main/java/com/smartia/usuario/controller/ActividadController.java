
package com.smartia.usuario.controller;

import com.smartia.usuario.service.ActividadService;
import com.smartia.usuario.service.AccesoEstudianteService;
import com.smartia.usuario.service.ControlPreguntaService;

import com.smartia.usuario.service.ActividadService.*;
import com.smartia.usuario.service.ControlPreguntaService.ControlDTO;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/actividades")
public class ActividadController {

    private final ActividadService servicio;
    private final AccesoEstudianteService acceso;
    private final ControlPreguntaService control;

    public ActividadController(
        ActividadService servicio,
        AccesoEstudianteService acceso,
        ControlPreguntaService control
    ) {
        this.servicio = servicio;
        this.acceso = acceso;
        this.control = control;
    }

    public record IniciarRequest(
        Long idEstudiante,
        Long idActividad
    ) {}

    public record RespuestaRequest(
        Long idPregunta,
        Long idOpcion
    ) {}

    public record Mensaje(String mensaje) {}

    public record ActivoDTO(Long idIntentoActividad) {}

    // ======================================
    // CATALOGO Y PREGUNTAS
    // ======================================

    @GetMapping("/{id}/preguntas")
    public List<PreguntaDTO> preguntas(
        @PathVariable Long id
    ) {
        return servicio.preguntas(id);
    }

    @GetMapping("/{id}/activo")
    public ActivoDTO activo(
        @PathVariable Long id,
        @RequestParam Long idEstudiante,
        Authentication authentication
    ) {
        acceso.verificarPropietario(
            authentication,
            idEstudiante
        );

        return new ActivoDTO(
            servicio.intentoActivo(idEstudiante, id)
        );
    }

    // ======================================
    // ACTIVIDADES
    // ======================================

    @PostMapping("/intentos")
    @ResponseStatus(HttpStatus.CREATED)
    public InicioDTO iniciar(
        @RequestBody IniciarRequest request,
        Authentication authentication
    ) {
        if (
            request == null ||
            request.idEstudiante() == null ||
            request.idActividad() == null
        ) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Faltan datos de la actividad"
            );
        }

        acceso.verificarPropietario(
            authentication,
            request.idEstudiante()
        );

        return servicio.iniciar(
            request.idEstudiante(),
            request.idActividad()
        );
    }

    @GetMapping("/intentos/{id}/estado")
    public EstadoDTO estado(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return servicio.estado(id);
    }

    @PostMapping("/intentos/{id}/finalizar-lectura")
    public EstadoDTO finalizarLectura(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return servicio.finalizarLectura(id);
    }

    @GetMapping("/intentos/{id}/preguntas")
    public List<PreguntaDTO> preguntasIntento(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return servicio.preguntasIntento(id);
    }

    // ======================================
    // HU-05: TIEMPO POR PREGUNTA
    // ======================================

    @GetMapping("/intentos/{id}/control")
    public ControlDTO consultarControl(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return control.estado(id);
    }

    @PostMapping("/intentos/{id}/control/iniciar")
    public ControlDTO iniciarPregunta(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return control.iniciarSiguiente(id);
    }

    @PostMapping("/intentos/{id}/control/{preguntaId}/responder")
    public ControlDTO responderTemporizada(
        @PathVariable Long id,
        @PathVariable Long preguntaId,
        @RequestBody RespuestaRequest request,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        if (
            request == null ||
            request.idOpcion() == null ||
            request.idPregunta() == null ||
            !preguntaId.equals(request.idPregunta())
        ) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Datos de respuesta incorrectos"
            );
        }

        return control.responder(
            id,
            preguntaId,
            request.idOpcion()
        );
    }

    // ======================================
    // HU-06: PENALIZAR SOLO UNA PREGUNTA
    // ======================================

    @PostMapping("/intentos/{id}/control/{preguntaId}/penalizar")
    public ControlDTO penalizarPregunta(
        @PathVariable Long id,
        @PathVariable Long preguntaId,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return control.penalizar(id, preguntaId);
    }

    // ======================================
    // RUTA ANTIGUA: NO PERMITIR EVASION
    // ======================================

    @PostMapping("/intentos/{id}/respuestas")
    public Mensaje responder(
        @PathVariable Long id,
        @RequestBody RespuestaRequest request,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Usa el control temporizado de preguntas"
        );
    }

    // ======================================
    // RESULTADOS
    // ======================================

    @PostMapping("/intentos/{id}/finalizar")
    public ResultadoDTO finalizar(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return servicio.finalizar(id);
    }

    @GetMapping("/intentos/{id}/resultado")
    public ResultadoDTO resultado(
        @PathVariable Long id,
        Authentication authentication
    ) {
        acceso.verificarIntentoActividad(
            authentication, id
        );

        return servicio.resultado(id);
    }
}
