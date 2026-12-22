package mx.cucii.school.platform.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.DisabledException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cubre SEG-4: el manejador global de errores responde códigos correctos
 * (409 en violaciones de BD, 400 en JSON malformado) y registra el error
 * real en los 500 sin exponer detalles al cliente.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void dataIntegrityViolationSeMapeaA409() {
        ResponseEntity<Map<String, String>> response = handler.handleDataIntegrity(
                new DataIntegrityViolationException("duplicate key"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).containsKey("error");
        // No se expone el detalle de la constraint al cliente.
        assertThat(response.getBody().get("error")).doesNotContain("duplicate");
    }

    @Test
    void jsonMalformadoSeMapeaA400() {
        ResponseEntity<Map<String, String>> response = handler.handleUnreadableBody(
                new HttpMessageNotReadableException("bad json", (org.springframework.http.HttpInputMessage) null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void errorGenericoResponde500ConMensajeGenerico() {
        ResponseEntity<Map<String, String>> response = handler.handleGeneric(
                new RuntimeException("NullPointerException interna con secretos"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().get("error")).isEqualTo("Error interno del servidor");
    }

    @Test
    void cuentaDesactivadaResponde401() {
        ResponseEntity<Map<String, String>> response = handler.handleDisabled(
                new DisabledException("La cuenta está desactivada"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void conflictoDeDependenciasResponde409() {
        ResponseEntity<Map<String, String>> response = handler.handleConflict(
                new ConflictException("No se puede eliminar definitivamente el usuario"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("error")).contains("eliminar definitivamente");
    }
}
