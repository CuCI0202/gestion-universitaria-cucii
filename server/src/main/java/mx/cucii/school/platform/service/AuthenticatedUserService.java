package mx.cucii.school.platform.service;

import lombok.RequiredArgsConstructor;
import mx.cucii.school.platform.model.Usuario;
import mx.cucii.school.platform.repository.UsuarioJdbcRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Resuelve el usuario autenticado a partir del {@link SecurityContext}.
 *
 * SEG-2: los datos del actor (p. ej. {@code registradoPor}) nunca deben
 * tomarse del cuerpo de la petición; siempre se derivan de la sesión
 * autenticada.
 */
@Service
@RequiredArgsConstructor
public class AuthenticatedUserService {

    private final UsuarioJdbcRepository usuarioRepository;

    /**
     * @return el usuario autenticado en la petición actual.
     * @throws org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
     *         si no hay autenticación en el contexto (no debería ocurrir en
     *         rutas protegidas por Spring Security).
     * @throws UsernameNotFoundException
     *         si la cuenta del token ya no existe en la base de datos.
     */
    public Usuario getCurrentUsuario() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException(
                    "No hay un usuario autenticado en el contexto");
        }
        return usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new UsernameNotFoundException(
                        "El usuario autenticado ya no existe en los registros"));
    }
}
