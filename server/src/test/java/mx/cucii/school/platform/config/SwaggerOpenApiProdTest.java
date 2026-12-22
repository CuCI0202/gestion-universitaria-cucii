package mx.cucii.school.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cubre SEG-3: con el perfil prod activo, Swagger/OpenAPI no debe estar
 * disponible de ninguna forma. Springdoc se deshabilita (sin handlers) y
 * SecurityConfig deniega /swagger-ui/** y /v3/**; con usuario anónimo la
 * denegación se traduce en 401 del authentication entry point.
 */
@SpringBootTest(properties = {
        "spring.profiles.active=prod",
        "spring.datasource.url=jdbc:postgresql://localhost:5432/prod-test",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "security.jwt.secret=test-secret-key-prod-0123456789abcdef",
        "app.cors.allowed-origins=http://localhost:4200"
})
@AutoConfigureMockMvc
class SwaggerOpenApiProdTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void apiDocsAreNotExposedInProd() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerUiIsNotExposedInProd() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isUnauthorized());
    }
}
