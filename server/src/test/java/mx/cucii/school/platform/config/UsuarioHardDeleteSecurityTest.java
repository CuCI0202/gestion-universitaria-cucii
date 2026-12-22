package mx.cucii.school.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cubre SEG-5: el hard-delete de usuarios (?deactivate=false) está reservado
 * al rol admin. Docente y anónimos son rechazados por seguridad antes de
 * tocar la base de datos.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UsuarioHardDeleteSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void hardDeleteSinAutenticacionResponde401() throws Exception {
        mockMvc.perform(delete("/usuarios/1").param("deactivate", "false"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "DOCENTE")
    void hardDeleteConSesionDocenteEsRechazado() throws Exception {
        mockMvc.perform(delete("/usuarios/1").param("deactivate", "false"))
                .andExpect(status().isForbidden());
    }
}
