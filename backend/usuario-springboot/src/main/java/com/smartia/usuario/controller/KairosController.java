package com.smartia.usuario.controller;

import com.smartia.usuario.service.KairosService;
import com.smartia.usuario.service.ContextoAcademicoKairosService;
import com.smartia.usuario.service.ChatPersistenteService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/kairos")
public class KairosController {

    private final KairosService servicio;
    private final ContextoAcademicoKairosService contextoAcademico;
    private final ChatPersistenteService chats;

    public KairosController(
            KairosService servicio,
            ContextoAcademicoKairosService contextoAcademico,
            ChatPersistenteService chats) {
        this.servicio = servicio;
        this.contextoAcademico = contextoAcademico;
        this.chats = chats;
    }

    // rol: "usuario" o "kairos". El historial viene del chat en React.
    public record MensajeDTO(String rol, String texto) {}

    public record PreguntaDTO(String pregunta, List<MensajeDTO> historial,String solicitudId,String imagen,Boolean autorizoImagen) {}

    public record RespuestaDTO(String asistente, String respuesta) {}

    @GetMapping("/conversaciones")
    public List<Map<String,Object>> conversaciones(Authentication auth) {return chats.conversaciones(auth);}

    @PostMapping("/conversaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> crear(Authentication auth) {return chats.crear(auth);}

    @GetMapping("/conversaciones/{id}/mensajes")
    public List<Map<String,Object>> mensajes(Authentication auth,@PathVariable long id) {return chats.mensajes(auth,id);}

    @DeleteMapping("/conversaciones/{id}")
    public Map<String,String> eliminar(Authentication auth,@PathVariable long id) {return chats.eliminar(auth,id);}

    // El contexto y el historial se obtienen exclusivamente en backend.
    @PostMapping("/conversaciones/{id}/preguntar")
    public RespuestaDTO preguntarEnChat(@PathVariable long id,@RequestBody PreguntaDTO datos, Authentication auth) {
        // Consulta de propiedad ANTES de llamar a Gemini.
        var historial=chats.ventana(auth,id);
        if(datos==null)throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,"Escribe tu pregunta");
        var turno=datos.solicitudId()==null?java.util.UUID.randomUUID():java.util.UUID.fromString(datos.solicitudId());
        var anterior=chats.turno(auth,id,turno.toString());
        if(anterior!=null)return new RespuestaDTO("Kairos",anterior);
        if(datos.imagen()!=null && !Boolean.TRUE.equals(datos.autorizoImagen()))throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,"Autoriza el envío de la imagen");
        String contexto=contextoAcademico.obtener(auth);
        String respuesta=servicio.responder(datos==null?null:datos.pregunta(),historial,contexto,datos.imagen());
        respuesta=chats.guardarTurno(auth,id,turno.toString(),datos.pregunta(),respuesta);
        return new RespuestaDTO("Kairos",respuesta);
    }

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
