package mx.cucii.school.platform.dto;

import java.math.BigDecimal;

/**
 * SEG-2: no incluye {@code registradoPor}; el backend siempre asigna el
 * usuario autenticado en el {@code SecurityContext}.
 */
public record CalificacionRequest(
        Integer alumnoId,
        Integer grupoId,
        Integer materiaId,
        BigDecimal calificacion
) {}
