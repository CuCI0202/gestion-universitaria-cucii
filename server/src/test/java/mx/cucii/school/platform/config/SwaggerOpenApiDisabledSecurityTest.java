package mx.cucii.school.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cubre SEG-3 capa 2: aunque springdoc siga en el classpath, si la propiedad
 * {@code springdoc.api-docs.enabled} es {@code false} SecurityConfig deniega
 * las rutas de Swagger; con usuario anónimo la denegación llega como 401 del
 * entry point. Así, aunque alguien re-habilite springdoc en producción, la
 * exposición sigue bloqueada.
 */
@SpringBootTest(properties = {
        "springdoc.api-docs.enabled=false",
        "springdoc.swagger-ui.enabled=false"
})
@AutoConfigureMockMvc
class SwaggerOpenApiDisabledSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void securityDeniesApiDocsWhenDisabled() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    void securityDeniesSwaggerUiWhenDisabled() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
    }
}
