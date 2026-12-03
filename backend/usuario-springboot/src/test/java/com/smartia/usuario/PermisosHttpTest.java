package com.smartia.usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PermisosHttpTest {
    @Autowired MockMvc mvc;
    @Test void exigeLogin() throws Exception {
        mvc.perform(get("/api/usuarios/me")).andExpect(status().isUnauthorized());
    }
    @Test void alumnoNoAdministra() throws Exception {
        mvc.perform(get("/api/admin/usuarios").with(user("alumna").roles("ESTUDIANTE"))).andExpect(status().isForbidden());
    }
    @Test void docenteNoUsaTutorDelEstudiante() throws Exception {
        mvc.perform(get("/api/kairos/conversaciones").with(user("docente").roles("DOCENTE"))).andExpect(status().isForbidden());
    }
}
