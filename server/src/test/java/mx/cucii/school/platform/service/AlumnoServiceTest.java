package mx.cucii.school.platform.service;

import mx.cucii.school.platform.dto.AlumnoRequest;
import mx.cucii.school.platform.dto.AlumnoResponse;
import mx.cucii.school.platform.model.Alumno;
import mx.cucii.school.platform.repository.AlumnoGrupoJdbcRepository;
import mx.cucii.school.platform.repository.AlumnoJdbcRepository;
import mx.cucii.school.platform.repository.CalificacionJdbcRepository;
import mx.cucii.school.platform.repository.EstatusAlumnoJdbcRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cubre SEG-4: validaciones de alumnos (CURP con formato, normalización a
 * mayúsculas, correo institucional obligatorio y con formato válido).
 */
@ExtendWith(MockitoExtension.class)
class AlumnoServiceTest {

    private static final String CURP_VALIDA = "HELO010101HDFRRS09";

    @Mock
    private AlumnoJdbcRepository repository;

    @Mock
    private EstatusAlumnoJdbcRepository estatusAlumnoRepository;

    @Mock
    private AlumnoGrupoJdbcRepository alumnoGrupoRepository;

    @Mock
    private CalificacionJdbcRepository calificacionRepository;

    private AlumnoService service;

    @BeforeEach
    void setUp() {
        service = new AlumnoService(repository, estatusAlumnoRepository,
                alumnoGrupoRepository, calificacionRepository);
    }

    private AlumnoRequest requestValida() {
        return new AlumnoRequest("Carlos", "López", "Mora", CURP_VALIDA,
                "carlos.lopez@cucii.edu.mx", 1);
    }

    private void stubReferenciasValidas() {
        when(estatusAlumnoRepository.existsById(1)).thenReturn(true);
    }

    @Test
    void createConCurpInvalidoEsRechazado() {
        var request = new AlumnoRequest("Carlos", "López", "Mora", "12345",
                "carlos@cucii.edu.mx", 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CURP");
    }

    @Test
    void createSinCorreoInstitucionalEsRechazado() {
        var request = new AlumnoRequest("Carlos", "López", "Mora", CURP_VALIDA, null, 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("correo institucional");
    }

    @Test
    void createConCorreoInvalidoEsRechazado() {
        var request = new AlumnoRequest("Carlos", "López", "Mora", CURP_VALIDA, "correo-raro", 1);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("correo institucional");
    }

    @Test
    void createNormalizaCurpAMayusculasYTrim() {
        stubReferenciasValidas();
        when(repository.findByCurp("HELO010101HDFRRS09")).thenReturn(Optional.empty());
        when(repository.save(any(Alumno.class))).thenAnswer(inv -> {
            Alumno a = inv.getArgument(0);
            return new Alumno(5, a.nombres(), a.primerApellido(), a.segundoApellido(),
                    a.curp(), a.correoInstitucional(), a.estatusId(), true, null, null);
        });
        var request = new AlumnoRequest(" Carlos ", "López", "Mora",
                " helo010101hdfrrs09 ", " Carlos.Lopez@CUCII.edu.mx ", 1);

        AlumnoResponse response = service.create(request);

        ArgumentCaptor<Alumno> captor = ArgumentCaptor.forClass(Alumno.class);
        verify(repository).save(captor.capture());
        Alumno saved = captor.getValue();
        assertThat(saved.curp()).isEqualTo("HELO010101HDFRRS09");
        assertThat(saved.correoInstitucional()).isEqualTo("carlos.lopez@cucii.edu.mx");
        assertThat(saved.nombres()).isEqualTo("Carlos");
        assertThat(response.curp()).isEqualTo("HELO010101HDFRRS09");
    }

    @Test
    void createConCurpDuplicadoEsRechazado() {
        stubReferenciasValidas();
        when(repository.findByCurp(any())).thenReturn(Optional.of(
                new Alumno(8, "Otro", "Alumno", null, "HELO010101HDFRRS09", "otro@cucii.edu.mx", 1, true, null, null)));

        assertThatThrownBy(() -> service.create(requestValida()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CURP");
    }

    @Test
    void updateRechazaCurpDuplicadoDeOtroAlumno() {
        // El alumno existente tiene otro CURP; el nuevo CURP ya pertenece a otro.
        Alumno existing = new Alumno(5, "Carlos", "López", "Mora", "MELO010101HDFRRS09",
                "carlos@cucii.edu.mx", 1, true, null, null);
        when(repository.findById(5)).thenReturn(Optional.of(existing));
        stubReferenciasValidas();
        when(repository.findByCurp(CURP_VALIDA)).thenReturn(Optional.of(
                new Alumno(8, "Otro", "Alumno", null, CURP_VALIDA, "otro@cucii.edu.mx", 1, true, null, null)));

        assertThatThrownBy(() -> service.update(5, requestValida()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CURP");
    }

    @Test
    void updatePermiteConservarElMismoCurp() {
        Alumno existing = new Alumno(5, "Carlos", "López", "Mora", CURP_VALIDA,
                "carlos.lopez@cucii.edu.mx", 1, true, null, null);
        when(repository.findById(5)).thenReturn(Optional.of(existing));
        stubReferenciasValidas();
        when(repository.save(any(Alumno.class))).thenAnswer(inv -> inv.getArgument(0));

        service.update(5, requestValida());

        verify(repository).save(any(Alumno.class));
    }
}
