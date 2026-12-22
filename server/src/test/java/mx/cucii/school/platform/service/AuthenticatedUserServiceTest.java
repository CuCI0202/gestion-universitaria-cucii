package mx.cucii.school.platform.service;

import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticatedUserServiceTest {

    @Mock
    private UsuarioJdbcRepository usuarioRepository;

    private AuthenticatedUserService service;

    @BeforeEach
    void setUp() {
        service = new AuthenticatedUserService(usuarioRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void simulateAuthenticatedSession(String email) {
        UserDetails details = User.builder()
                .username(email)
                .password("n/a")
                .roles("DOCENTE")
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }

    @Test
    void returnsAuthenticatedUsuarioFromSecurityContext() {
        simulateAuthenticatedSession("ana@cucii.mx");
        Usuario usuario = new Usuario(7, "Ana", "López", "ana@cucii.mx", "$2a$hash", 2, 1,
                true, null, null);
        when(usuarioRepository.findByEmail("ana@cucii.mx")).thenReturn(Optional.of(usuario));

        assertThat(service.getCurrentUsuario()).isEqualTo(usuario);
    }

    @Test
    void throwsWhenThereIsNoAuthentication() {
        assertThatThrownBy(service::getCurrentUsuario)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void throwsWhenAuthenticatedUserNoLongerExists() {
        simulateAuthenticatedSession("fantasma@cucii.mx");
        when(usuarioRepository.findByEmail("fantasma@cucii.mx")).thenReturn(Optional.empty());

        assertThatThrownBy(service::getCurrentUsuario)
                .isInstanceOf(org.springframework.security.core.userdetails.UsernameNotFoundException.class);
    }
}
