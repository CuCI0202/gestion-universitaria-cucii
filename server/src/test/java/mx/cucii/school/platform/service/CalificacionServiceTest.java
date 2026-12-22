package mx.cucii.school.platform.service;

import mx.cucii.school.platform.dto.CalificacionRequest;
import mx.cucii.school.platform.model.Alumno;
import mx.cucii.school.platform.model.AlumnoGrupo;
import mx.cucii.school.platform.model.Calificacion;
import mx.cucii.school.platform.model.Grupo;
import mx.cucii.school.platform.model.Materia;
import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.AlumnoGrupoJdbcRepository;
import mx.cucii.school.platform.repository.AlumnoJdbcRepository;
import mx.cucii.school.platform.repository.CalificacionJdbcRepository;
import mx.cucii.school.platform.repository.GrupoJdbcRepository;
import mx.cucii.school.platform.repository.MateriaJdbcRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cubre SEG-2: el backend asigna {@code registradoPor} a partir del usuario
 * autenticado y nunca del cuerpo de la petición; el PUT conserva al
 * registrador original.
 */
@ExtendWith(MockitoExtension.class)
class CalificacionServiceTest {

    @Mock
    private CalificacionJdbcRepository repository;

    @Mock
    private AlumnoJdbcRepository alumnoRepository;

    @Mock
    private GrupoJdbcRepository grupoRepository;

    @Mock
    private MateriaJdbcRepository materiaRepository;

    @Mock
    private AlumnoGrupoJdbcRepository alumnoGrupoRepository;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    private CalificacionService service;

    @BeforeEach
    void setUp() {
        service = new CalificacionService(repository, alumnoRepository, grupoRepository,
                materiaRepository, alumnoGrupoRepository, authenticatedUserService);
    }

    private void stubReferences() {
        when(alumnoRepository.findById(10)).thenReturn(Optional.of(mock(Alumno.class)));
        when(grupoRepository.findById(20)).thenReturn(Optional.of(mock(Grupo.class)));
        when(materiaRepository.findById(30)).thenReturn(Optional.of(mock(Materia.class)));
    }

    private void stubActiveEnrollment() {
        AlumnoGrupo inscripcion = new AlumnoGrupo(1, 10, 20, true, null);
        when(alumnoGrupoRepository.findByAlumnoIdAndGrupoId(10, 20)).thenReturn(Optional.of(inscripcion));
    }

    private void stubAuthenticatedUser(int usuarioId) {
        when(authenticatedUserService.getCurrentUsuario()).thenReturn(new Usuario(
                usuarioId, "Ana", "López", "ana@cucii.mx", "$2a$hash", 2, 1, true, null, null));
    }

    private CalificacionRequest request() {
        return new CalificacionRequest(10, 20, 30, new BigDecimal("85.5"));
    }

    @Test
    void createAssignsAuthenticatedUserAsRegistradoPor() {
        stubReferences();
        stubActiveEnrollment();
        stubAuthenticatedUser(7);
        when(repository.findByAlumnoIdAndGrupoIdAndMateriaId(10, 20, 30)).thenReturn(Optional.empty());
        when(repository.save(any(Calificacion.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(request());

        ArgumentCaptor<Calificacion> captor = ArgumentCaptor.forClass(Calificacion.class);
        verify(repository).save(captor.capture());
        Calificacion saved = captor.getValue();
        assertThat(saved.registradoPor()).isEqualTo(7);
        assertThat(saved.isActive()).isTrue();
    }

    @Test
    void createReactivatesArchivedGradeWithAuthenticatedUser() {
        stubReferences();
        stubActiveEnrollment();
        stubAuthenticatedUser(7);
        OffsetDateTime createdAt = OffsetDateTime.now().minusDays(5);
        Calificacion archived = new Calificacion(99, 10, 20, 30, new BigDecimal("60"),
                5, false, createdAt, createdAt.minusDays(1));
        when(repository.findByAlumnoIdAndGrupoIdAndMateriaId(10, 20, 30)).thenReturn(Optional.of(archived));
        when(repository.save(any(Calificacion.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(request());

        ArgumentCaptor<Calificacion> captor = ArgumentCaptor.forClass(Calificacion.class);
        verify(repository).save(captor.capture());
        Calificacion saved = captor.getValue();
        assertThat(saved.id()).isEqualTo(99);
        // El actor de la reactivación es el usuario autenticado, no un valor del cliente.
        assertThat(saved.registradoPor()).isEqualTo(7);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.calificacion()).isEqualByComparingTo(new BigDecimal("85.5"));
    }

    @Test
    void updatePreservesOriginalRegistradoPor() {
        stubReferences();
        stubActiveEnrollment();
        OffsetDateTime createdAt = OffsetDateTime.now().minusDays(5);
        Calificacion existing = new Calificacion(99, 10, 20, 30, new BigDecimal("60"),
                5, true, createdAt, createdAt);
        when(repository.findById(99)).thenReturn(Optional.of(existing));
        when(repository.save(any(Calificacion.class))).thenAnswer(inv -> inv.getArgument(0));

        service.update(99, request());

        ArgumentCaptor<Calificacion> captor = ArgumentCaptor.forClass(Calificacion.class);
        verify(repository).save(captor.capture());
        Calificacion saved = captor.getValue();
        assertThat(saved.registradoPor()).isEqualTo(5);
        assertThat(saved.calificacion()).isEqualByComparingTo(new BigDecimal("85.5"));
        assertThat(saved.createdAt()).isEqualTo(createdAt);
    }
}
