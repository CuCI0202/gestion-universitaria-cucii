package mx.cucii.school.platform.exception;

/**
 * Conflicto con el estado actual de los datos (p. ej. intentar eliminar
 * definitivamente un usuario que aún tiene dependencias). Se responde 409.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
