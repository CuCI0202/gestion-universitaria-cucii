package mx.cucii.school.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cubre SEG-3 en desarrollo: Swagger/OpenAPI sigue disponible con el perfil
 * por defecto, y si springdoc se apaga (cualquier perfil) las rutas quedan
 * denegadas a nivel de seguridad (403), aunque el classpath las exponga.
 */
@SpringBootTest(properties = "server.error.whitelabel.enabled=false")
@AutoConfigureMockMvc
class SwaggerOpenApiDevTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void apiDocsAreAvailableInDev() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
