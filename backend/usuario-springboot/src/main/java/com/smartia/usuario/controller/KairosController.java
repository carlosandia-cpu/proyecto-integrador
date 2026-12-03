package com.smartia.usuario.controller;

import com.smartia.usuario.service.KairosService;
import com.smartia.usuario.service.ContextoAcademicoKairosService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/kairos")
public class KairosController {

    private final KairosService servicio;
    private final ContextoAcademicoKairosService contextoAcademico;

    public KairosController(
            KairosService servicio,
            ContextoAcademicoKairosService contextoAcademico) {
        this.servicio = servicio;
        this.contextoAcademico = contextoAcademico;
    }

    // rol: "usuario" o "kairos". El historial viene del chat en React.
    public record MensajeDTO(String rol, String texto) {}

    public record PreguntaDTO(String pregunta, List<MensajeDTO> historial) {}

    public record RespuestaDTO(String asistente, String respuesta) {}

    @PostMapping("/preguntar")
    public RespuestaDTO preguntar(
            @RequestBody PreguntaDTO datos,
            Authentication authentication) {
        // El contexto se obtiene del usuario autenticado; nunca del ID enviado por React.
        String contexto = contextoAcademico.obtener(authentication);
        String respuesta = servicio.responder(
            datos == null ? null : datos.pregunta(),
            datos == null ? null : datos.historial(),
            contexto
        );
        return new RespuestaDTO("Kairos", respuesta);
    }
}
