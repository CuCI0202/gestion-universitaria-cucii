package mx.cucii.school.platform.service;

import lombok.RequiredArgsConstructor;
import mx.cucii.school.platform.dto.UsuarioRequest;
import mx.cucii.school.platform.dto.UsuarioResponse;
import mx.cucii.school.platform.dto.PageResponse;
import mx.cucii.school.platform.exception.ConflictException;
import mx.cucii.school.platform.exception.ResourceNotFoundException;
import mx.cucii.school.platform.model.Rol;
import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.PlantelJdbcRepository;
import mx.cucii.school.platform.repository.ProfesorGrupoJdbcRepository;
import mx.cucii.school.platform.repository.RolJdbcRepository;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioJdbcRepository usuarioRepository;
    private final RolJdbcRepository rolRepository;
    private final ProfesorGrupoJdbcRepository profesorGrupoRepository;
    private final PlantelJdbcRepository plantelRepository;
    private final PasswordEncoder passwordEncoder;

    private static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$";

    public PageResponse<UsuarioResponse> findAll(int page, int size, String search,
                                                 Integer rolId, Integer plantelId,
                                                 Boolean isActive, String sortBy, String sortDir) {
        if (page < 0) throw new IllegalArgumentException("La página no puede ser negativa");
        if (size < 1) throw new IllegalArgumentException("El tamaño de página debe ser al menos 1");
        if (size > 100) throw new IllegalArgumentException("El tamaño de página no puede ser mayor a 100");

        long totalElements = usuarioRepository.countFiltered(search, rolId, plantelId, isActive);
        int totalPages = (int) Math.ceil((double) totalElements / size);
        int offset = page * size;

        List<UsuarioResponse> content = usuarioRepository.findAll(size, offset, search, rolId, plantelId, isActive, sortBy, sortDir).stream()
                .map(this::toResponse)
                .toList();

        return new PageResponse<>(content, totalElements, totalPages, page, size);
    }

    public UsuarioResponse findById(Integer id) {
        return usuarioRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + id));
    }

    @Transactional
    public UsuarioResponse create(UsuarioRequest request) {
        request = normalizeEmail(request);
        validateRequest(request, true);

        usuarioRepository.findByEmail(request.email()).ifPresent(u -> {
            throw new IllegalArgumentException("El email ya está registrado");
        });
        requireRolExists(request.rolId());
        requirePlantelExists(request.plantelId());

        OffsetDateTime now = OffsetDateTime.now();
        Usuario nuevo = new Usuario(
                null,
                request.nombre(),
                request.apellido(),
                request.email(),
                passwordEncoder.encode(request.password()),
                request.rolId(),
                request.plantelId(),
                true,
                now,
                now
        );
        return toResponse(usuarioRepository.save(nuevo));
    }

    @Transactional
    public UsuarioResponse update(Integer id, UsuarioRequest request) {
        Usuario existing = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + id));
        request = normalizeEmail(request);
        validateRequest(request, false);
        if (!existing.email().equals(request.email())) {
            usuarioRepository.findByEmail(request.email()).ifPresent(u -> {
                throw new IllegalArgumentException("El email ya está registrado");
            });
        }
        requireRolExists(request.rolId());
        requirePlantelExists(request.plantelId());
        String passwordHash = (request.password() != null && !request.password().isBlank())
                ? passwordEncoder.encode(request.password())
                : existing.passwordHash();
        Usuario updated = new Usuario(
                existing.id(),
                request.nombre(),
                request.apellido(),
                request.email(),
                passwordHash,
                request.rolId(),
                request.plantelId(),
                existing.isActive(),
                existing.createdAt(),
                OffsetDateTime.now()
        );
        return toResponse(usuarioRepository.save(updated));
    }

    /**
     * SEG-5: `deactivate=true` archiva (operación administrativa habitual);
     * `deactivate=false` elimina definitivamente, uso reservado al admin para
     * usuarios creados por error. El hard-delete se bloquea con un mensaje
     * claro si el usuario aún tiene asignaciones profesor-grupo (la FK es
     * ON DELETE RESTRICT y antes provocaba un 500).
     */
    @Transactional
    public void delete(Integer id, boolean deactivate) {
        if (!usuarioRepository.findById(id).isPresent()) {
            throw new ResourceNotFoundException("Usuario no encontrado: " + id);
        }
        if (deactivate) {
            long asignaciones = profesorGrupoRepository.countActiveByUsuario(id);
            if (asignaciones > 0) {
                throw new IllegalArgumentException(
                        "No se puede archivar el usuario: tiene " + asignaciones
                                + " asignación(es) profesor-grupo activa(s)");
            }
            usuarioRepository.softDeleteById(id, OffsetDateTime.now());
        } else {
            long asignaciones = profesorGrupoRepository.countAllByUsuario(id);
            if (asignaciones > 0) {
                throw new ConflictException(
                        "No se puede eliminar definitivamente el usuario: tiene " + asignaciones
                                + " asignación(es) profesor-grupo (activas o archivadas). "
                                + "Elimínalas primero o archiva el usuario.");
            }
            usuarioRepository.deleteById(id);
        }
    }

    @Transactional
    public UsuarioResponse restore(Integer id) {
        Usuario existing = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + id));
        if (!existing.isActive()) {
            usuarioRepository.restoreById(id, OffsetDateTime.now());
        }
        return toResponse(usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + id)));
    }

    /** SEG-4: el email se guarda normalizado (trim + minúsculas). */
    private UsuarioRequest normalizeEmail(UsuarioRequest request) {
        if (request.email() == null) {
            return request;
        }
        return new UsuarioRequest(request.nombre(), request.apellido(),
                request.email().trim().toLowerCase(), request.password(),
                request.rolId(), request.plantelId());
    }

    /**
     * Validaciones de SEG-4: campos obligatorios, formato de email y
     * normalización (trim + minúsculas) antes de llegar a la BD.
     *
     * @param requirePassword la contraseña es obligatoria solo al crear; en
     *                        update, si no se envía se conserva la actual.
     */
    private void validateRequest(UsuarioRequest request, boolean requirePassword) {
        if (request.nombre() == null || request.nombre().isBlank()) {
            throw new IllegalArgumentException("El nombre es obligatorio");
        }
        if (request.apellido() == null || request.apellido().isBlank()) {
            throw new IllegalArgumentException("El apellido es obligatorio");
        }
        if (request.email() == null || request.email().isBlank()) {
            throw new IllegalArgumentException("El email es obligatorio");
        }
        if (!request.email().matches(EMAIL_REGEX)) {
            throw new IllegalArgumentException("El formato del email es inválido");
        }
        if (requirePassword && (request.password() == null || request.password().isBlank())) {
            throw new IllegalArgumentException("La contraseña es obligatoria");
        }
        if (request.rolId() == null) {
            throw new IllegalArgumentException("El rol es obligatorio");
        }
    }

    private void requireRolExists(Integer rolId) {
        rolRepository.findById(rolId)
                .orElseThrow(() -> new IllegalArgumentException("El rol indicado no existe"));
    }

    private void requirePlantelExists(Integer plantelId) {
        if (plantelId == null) {
            return;
        }
        plantelRepository.findById(plantelId)
                .orElseThrow(() -> new IllegalArgumentException("El plantel indicado no existe"));
    }

    private UsuarioResponse toResponse(Usuario u) {
        String rolNombre = rolRepository.findById(u.rolId())
                .map(Rol::nombre)
                .orElse("");
        return new UsuarioResponse(
                u.id(), u.nombre(), u.apellido(), u.email(),
                u.rolId(), rolNombre,
                u.plantelId(), u.isActive(),
                u.createdAt(), u.updatedAt()
        );
    }
}
