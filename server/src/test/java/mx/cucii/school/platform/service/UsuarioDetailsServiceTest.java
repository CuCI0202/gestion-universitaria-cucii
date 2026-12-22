package mx.cucii.school.platform.service;

import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.RolJdbcRepository;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioDetailsServiceTest {

    @Mock
    private UsuarioJdbcRepository usuarioRepository;

    @Mock
    private RolJdbcRepository rolRepository;

    private UsuarioDetailsService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioDetailsService(usuarioRepository, rolRepository);
    }

    private Usuario usuario(boolean activo) {
        return new Usuario(1, "Ana", "López", "ana@cucii.mx", "$2a$hash", 1, 1,
                activo, null, null);
    }

    private mx.cucii.school.platform.model.Rol rol() {
        return new mx.cucii.school.platform.model.Rol(1, "Admin", "Administrador", true, null);
    }

    @Test
    void activeUserIsEnabledWithRoleAuthority() {
        when(usuarioRepository.findByEmail("ana@cucii.mx")).thenReturn(Optional.of(usuario(true)));
        when(rolRepository.findById(1)).thenReturn(Optional.of(rol()));

        UserDetails details = service.loadUserByUsername("ana@cucii.mx");

        assertThat(details.isEnabled()).isTrue();
        assertThat(details.getUsername()).isEqualTo("ana@cucii.mx");
        assertThat(details.getAuthorities())
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    @Test
    void inactiveUserIsDisabled() {
        when(usuarioRepository.findByEmail("ana@cucii.mx")).thenReturn(Optional.of(usuario(false)));
        when(rolRepository.findById(1)).thenReturn(Optional.of(rol()));

        UserDetails details = service.loadUserByUsername("ana@cucii.mx");

        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void unknownUserThrowsNotFound() {
        when(usuarioRepository.findByEmail("na@cucii.mx")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("na@cucii.mx"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
