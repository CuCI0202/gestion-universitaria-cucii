package mx.cucii.school.platform.service;

import mx.cucii.school.platform.dto.ProfesorGrupoRequest;
import mx.cucii.school.platform.model.Grupo;
import mx.cucii.school.platform.model.Materia;
import mx.cucii.school.platform.model.ProfesorGrupo;
import mx.cucii.school.platform.model.Rol;
import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.GrupoJdbcRepository;
import mx.cucii.school.platform.repository.MateriaJdbcRepository;
import mx.cucii.school.platform.repository.ProfesorGrupoJdbcRepository;
import mx.cucii.school.platform.repository.RolJdbcRepository;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cubre SEG-4: solo usuarios con rol docente pueden asignarse a un grupo, y
 * la materia debe pertenecer al plan de estudios del grupo.
 */
@ExtendWith(MockitoExtension.class)
class ProfesorGrupoServiceTest {

    private static final int PLAN_ID = 500;

    @Mock
    private ProfesorGrupoJdbcRepository repository;

    @Mock
    private UsuarioJdbcRepository usuarioRepository;

    @Mock
    private GrupoJdbcRepository grupoRepository;

    @Mock
    private MateriaJdbcRepository materiaRepository;

    @Mock
    private RolJdbcRepository rolRepository;

    private ProfesorGrupoService service;

    @BeforeEach
    void setUp() {
        service = new ProfesorGrupoService(repository, usuarioRepository,
                grupoRepository, materiaRepository, rolRepository);
    }

    private void stubDocente(int usuarioId) {
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(new Usuario(
                usuarioId, "Ana", "López", "ana@cucii.mx", "$2a$hash", 3, 1, true, null, null)));
        when(rolRepository.findById(3)).thenReturn(Optional.of(new Rol(3, "docente", "Docente", true, null)));
    }

    private void stubGrupoYMateriaConMismoPlan() {
        when(grupoRepository.findById(20)).thenReturn(Optional.of(new Grupo(
                20, "CG-1", "Grupo A", PLAN_ID, 1, true, null, null)));
        when(materiaRepository.findById(30)).thenReturn(Optional.of(new Materia(
                30, "Matemáticas", "MAT-1", null, 1, PLAN_ID, true, null, null)));
    }

    private ProfesorGrupoRequest request() {
        return new ProfesorGrupoRequest(7, 20, 30);
    }

    @Test
    void createConUsuarioNoDocenteEsRechazado() {
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(new Usuario(
                7, "Admin", "General", "admin@cucii.mx", "$2a$hash", 1, 1, true, null, null)));
        when(rolRepository.findById(1)).thenReturn(Optional.of(new Rol(1, "admin", "Admin", true, null)));

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("docente");
    }

    @Test
    void createConMateriaDeOtroPlanEsRechazada() {
        stubDocente(7);
        when(grupoRepository.findById(20)).thenReturn(Optional.of(new Grupo(
                20, "CG-1", "Grupo A", PLAN_ID, 1, true, null, null)));
        when(materiaRepository.findById(30)).thenReturn(Optional.of(new Materia(
                30, "Materia de otro plan", "OTRA", null, 1, 999, true, null, null)));

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plan de estudios");
    }

    @Test
    void createAsignacionValidaSeGuarda() {
        stubDocente(7);
        stubGrupoYMateriaConMismoPlan();
        when(repository.findByUsuarioIdAndGrupoIdAndMateriaId(7, 20, 30)).thenReturn(Optional.empty());
        when(repository.save(any(ProfesorGrupo.class))).thenAnswer(inv -> {
            ProfesorGrupo pg = inv.getArgument(0);
            return new ProfesorGrupo(11, pg.usuarioId(), pg.grupoId(), pg.materiaId(), true, null);
        });

        var response = service.create(request());

        ArgumentCaptor<ProfesorGrupo> captor = ArgumentCaptor.forClass(ProfesorGrupo.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().usuarioId()).isEqualTo(7);
        assertThat(response.id()).isEqualTo(11);
    }

    @Test
    void updateConMateriaDeOtroPlanEsRechazada() {
        when(repository.findById(11)).thenReturn(Optional.of(new ProfesorGrupo(
                11, 7, 20, 30, true, null)));
        stubDocente(7);
        when(grupoRepository.findById(20)).thenReturn(Optional.of(new Grupo(
                20, "CG-1", "Grupo A", PLAN_ID, 1, true, null, null)));
        when(materiaRepository.findById(30)).thenReturn(Optional.of(new Materia(
                30, "Materia de otro plan", "OTRA", null, 1, 999, true, null, null)));

        assertThatThrownBy(() -> service.update(11, request()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plan de estudios");
    }
}
