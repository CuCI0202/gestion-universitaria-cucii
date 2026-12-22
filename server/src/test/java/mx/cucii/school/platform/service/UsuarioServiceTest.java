package mx.cucii.school.platform.service;

import mx.cucii.school.platform.dto.UsuarioRequest;
import mx.cucii.school.platform.dto.UsuarioResponse;
import mx.cucii.school.platform.exception.ConflictException;
import mx.cucii.school.platform.exception.ResourceNotFoundException;
import mx.cucii.school.platform.model.Plantel;
import mx.cucii.school.platform.model.Rol;
import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.PlantelJdbcRepository;
import mx.cucii.school.platform.repository.ProfesorGrupoJdbcRepository;
import mx.cucii.school.platform.repository.RolJdbcRepository;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cubre SEG-4: validaciones de backend en el CRUD de usuarios (obligatorios,
 * formato de email, contraseña al crear, rol y plantel existentes).
 */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioJdbcRepository usuarioRepository;

    @Mock
    private RolJdbcRepository rolRepository;

    @Mock
    private ProfesorGrupoJdbcRepository profesorGrupoRepository;

    @Mock
    private PlantelJdbcRepository plantelRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UsuarioService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(usuarioRepository, rolRepository, profesorGrupoRepository,
                plantelRepository, passwordEncoder);
    }

    private void stubReferenciasValidas() {
        when(rolRepository.findById(2)).thenReturn(Optional.of(new Rol(2, "docente", "Docente", true, null)));
        when(plantelRepository.findById(1)).thenReturn(Optional.of(new Plantel(
                1, "CUCII", null, null, null, null, null, null,
                "Veracruz", "Veracruz", "México", null, null, "Director", true, null, null)));
    }

    private UsuarioRequest requestValida() {
        return new UsuarioRequest("Beto", "Pérez", "Beto@CUCII.mx", "S3creta!", 2, 1);
    }

    @Test
    void createConNombreVacioEsRechazado() {
        var request = new UsuarioRequest("  ", "Pérez", "beto@cucii.mx", "S3creta!", 2, 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nombre");
    }

    @Test
    void createConEmailInvalidoEsRechazado() {
        var request = new UsuarioRequest("Beto", "Pérez", "no-es-un-email", "S3creta!", 2, 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
    }

    @Test
    void createSinPasswordEsRechazado() {
        var request = new UsuarioRequest("Beto", "Pérez", "beto@cucii.mx", " ", 2, 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contraseña");
    }

    @Test
    void createSinRolEsRechazado() {
        var request = new UsuarioRequest("Beto", "Pérez", "beto@cucii.mx", "S3creta!", null, 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rol");
    }

    @Test
    void createConRolInexistenteEsRechazado() {
        var request = requestValida();
        when(rolRepository.findById(2)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rol");
    }

    @Test
    void createConPlantelInexistenteEsRechazado() {
        var request = requestValida();
        when(rolRepository.findById(2)).thenReturn(Optional.of(new Rol(2, "docente", "Docente", true, null)));
        when(plantelRepository.findById(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plantel");
    }

    @Test
    void createNormalizaEmailAMinusculas() {
        stubReferenciasValidas();
        when(usuarioRepository.findByEmail("beto@cucii.mx")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            return new Usuario(9, u.nombre(), u.apellido(), u.email(), u.passwordHash(),
                    u.rolId(), u.plantelId(), true, null, null);
        });

        UsuarioResponse response = service.create(requestValida());

        assertThat(response.email()).isEqualTo("beto@cucii.mx");
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertThat(captor.getValue().passwordHash()).isEqualTo("$2a$hash");
    }

    @Test
    void updateConservaPasswordCuandoNoSeEnvia() {
        stubReferenciasValidas();
        Usuario existing = new Usuario(9, "Beto", "Pérez", "beto@cucii.mx", "$2a$vieja",
                2, 1, true, null, null);
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(existing));
        var request = new UsuarioRequest("Beto", "Pérez", "beto@cucii.mx", "", 2, 1);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        service.update(9, request);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertThat(captor.getValue().passwordHash()).isEqualTo("$2a$vieja");
    }

    // ── SEG-5: soft-delete vs hard-delete ────────────────────────────────────

    private Usuario usuarioExistente() {
        return new Usuario(9, "Beto", "Pérez", "beto@cucii.mx", "$2a$hash",
                2, 1, true, null, null);
    }

    @Test
    void archiveUsaSoftDeleteCuandoNoHayAsignacionesActivas() {
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(usuarioExistente()));
        when(profesorGrupoRepository.countActiveByUsuario(9)).thenReturn(0L);

        service.delete(9, true);

        verify(usuarioRepository).softDeleteById(eq(9), any());
        verify(usuarioRepository, never()).deleteById(any());
    }

    @Test
    void archiveConAsignacionesActivasEsRechazado() {
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(usuarioExistente()));
        when(profesorGrupoRepository.countActiveByUsuario(9)).thenReturn(2L);

        assertThatThrownBy(() -> service.delete(9, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("asignación");

        verify(usuarioRepository, never()).softDeleteById(any(), any());
    }

    @Test
    void hardDeleteEliminaCuandoNoHayAsignaciones() {
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(usuarioExistente()));
        when(profesorGrupoRepository.countAllByUsuario(9)).thenReturn(0L);

        service.delete(9, false);

        verify(usuarioRepository).deleteById(9);
        verify(usuarioRepository, never()).softDeleteById(any(), any());
    }

    @Test
    void hardDeleteBloqueaConAsignacionesActivasOArchivadas() {
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(usuarioExistente()));
        // countAllByUsuario incluye también las archivadas (FK ON DELETE RESTRICT)
        when(profesorGrupoRepository.countAllByUsuario(9)).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(9, false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("asignación")
                .hasMessageContaining("archiva");

        verify(usuarioRepository, never()).deleteById(any());
    }

    @Test
    void deleteUsuarioInexistenteLanza404() {
        when(usuarioRepository.findById(9)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9, false))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
