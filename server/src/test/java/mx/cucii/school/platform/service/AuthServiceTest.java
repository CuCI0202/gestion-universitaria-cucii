package mx.cucii.school.platform.service;

import mx.cucii.school.platform.dto.LoginRequest;
import mx.cucii.school.platform.dto.LoginResponse;
import mx.cucii.school.platform.dto.MeResponse;
import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.RolJdbcRepository;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Cubre SEG-1: usuarios archivados/inactivos no pueden iniciar sesión ni
 * consultar /auth/me. Se usa un ProviderManager con DaoAuthenticationProvider
 * real para reproducir el comportamiento de producción (el login se rechaza
 * con DisabledException cuando el UserDetails viene deshabilitado).
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioJdbcRepository usuarioRepository;

    @Mock
    private RolJdbcRepository rolRepository;

    private JwtService jwtService;
    private AuthService authService;
    private UsuarioDetailsService usuarioDetailsService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", "test-secret-key-seg1-0123456789abcdef");
        ReflectionTestUtils.setField(jwtService, "expiration", 3_600_000L);

        usuarioDetailsService = new UsuarioDetailsService(usuarioRepository, rolRepository);
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(usuarioDetailsService);
        provider.setPasswordEncoder(new BCryptPasswordEncoder());
        var authenticationManager = new ProviderManager(provider);

        authService = new AuthService(authenticationManager, usuarioRepository, rolRepository, jwtService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Usuario usuario(boolean activo) {
        String password = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("S3creta!");
        return new Usuario(1, "Ana", "López", "ana@cucii.mx", password, 1, 1,
                activo, null, null);
    }

    private mx.cucii.school.platform.model.Rol rol() {
        return new mx.cucii.school.platform.model.Rol(1, "Admin", "Administrador", true, null);
    }

    private void simulateAuthenticatedSession(String email) {
        UserDetails details = User.builder()
                .username(email)
                .password("n/a")
                .roles("ADMIN")
                .build();
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                details, null, details.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void loginWithActiveUserSucceeds() {
        when(usuarioRepository.findByEmail("ana@cucii.mx")).thenReturn(Optional.of(usuario(true)));
        when(rolRepository.findById(1)).thenReturn(Optional.of(rol()));

        LoginResponse response = authService.login(new LoginRequest("ana@cucii.mx", "S3creta!"));

        assertThat(response.token()).isNotBlank();
        assertThat(response.email()).isEqualTo("ana@cucii.mx");
    }

    @Test
    void loginWithInactiveUserIsRejected() {
        when(usuarioRepository.findByEmail("ana@cucii.mx")).thenReturn(Optional.of(usuario(false)));
        when(rolRepository.findById(1)).thenReturn(Optional.of(rol()));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@cucii.mx", "S3creta!")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void loginWithWrongPasswordIsRejected() {
        when(usuarioRepository.findByEmail("ana@cucii.mx")).thenReturn(Optional.of(usuario(true)));
        when(rolRepository.findById(1)).thenReturn(Optional.of(rol()));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@cucii.mx", "incorrecta")))
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class);
    }

    @Test
    void meWithInactiveUserIsRejected() {
        simulateAuthenticatedSession("ana@cucii.mx");
        when(usuarioRepository.findByEmail(anyString())).thenReturn(Optional.of(usuario(false)));

        assertThatThrownBy(() -> authService.me())
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void meWithActiveUserReturnsProfile() {
        simulateAuthenticatedSession("ana@cucii.mx");
        when(usuarioRepository.findByEmail(anyString())).thenReturn(Optional.of(usuario(true)));

        MeResponse me = authService.me();

        assertThat(me.email()).isEqualTo("ana@cucii.mx");
        assertThat(me.nombre()).isEqualTo("Ana");
    }
}
