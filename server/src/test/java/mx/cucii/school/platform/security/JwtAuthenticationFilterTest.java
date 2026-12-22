package mx.cucii.school.platform.security;

import jakarta.servlet.ServletException;
import mx.cucii.school.platform.service.JwtService;
import mx.cucii.school.platform.service.UsuarioDetailsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Cubre SEG-1: un token vigente de un usuario archivado/inactivo no debe
 * autenticar ninguna petición (el endpoint responde 401 vía entry point).
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private UsuarioDetailsService usuarioDetailsService;

    private JwtService jwtService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", "test-secret-key-seg1-0123456789abcdef");
        ReflectionTestUtils.setField(jwtService, "expiration", 3_600_000L);
        filter = new JwtAuthenticationFilter(jwtService, usuarioDetailsService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private UserDetails details(boolean enabled) {
        return User.builder()
                .username("ana@cucii.mx")
                .password("n/a")
                .roles("ADMIN")
                .disabled(!enabled)
                .build();
    }

    private MockHttpServletRequest requestWithToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/calificaciones");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }

    private void runFilter(MockHttpServletRequest request) throws ServletException, IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
    }

    @Test
    void requestWithoutTokenIsNotAuthenticated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/calificaciones");

        runFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void validTokenOfActiveUserAuthenticates() throws Exception {
        String token = jwtService.generateToken("ana@cucii.mx", 1);
        when(usuarioDetailsService.loadUserByUsername("ana@cucii.mx")).thenReturn(details(true));

        runFilter(requestWithToken(token));

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("ana@cucii.mx");
    }

    @Test
    void validTokenOfInactiveUserDoesNotAuthenticate() throws Exception {
        String token = jwtService.generateToken("ana@cucii.mx", 1);
        when(usuarioDetailsService.loadUserByUsername("ana@cucii.mx")).thenReturn(details(false));

        runFilter(requestWithToken(token));

        // Sin autenticación en el contexto, el entry point de Spring Security
        // responde 401 en las rutas protegidas.
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void tamperedTokenDoesNotAuthenticate() throws Exception {
        String token = jwtService.generateToken("ana@cucii.mx", 1) + "x";

        runFilter(requestWithToken(token));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
