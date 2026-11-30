package mx.uv.fiee.uventa.config;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

@ExtendWith(MockitoExtension.class)
class SecurityConfigTest {

    private static final String CORREO = "zs21022478@estudiantes.uv.mx";

    @Mock
    private UsuarioRepository usuarios;

    @Test
    void asignaLaAutoridadDelRolDeLaCuentaAlLoginMicrosoft() {
        Usuario usuario = new Usuario();
        usuario.setRol(Rol.ADMIN);
        when(usuarios.findByCorreoInstitucionalIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));

        var authorities = new SecurityConfig(null, usuarios).userAuthoritiesMapper("")
                .mapAuthorities(Set.of(oidcAuthority(Map.of("email", CORREO))));

        assertTrue(authorities.contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void usaPreferredUsernameCuandoMicrosoftNoEntregaEmail() {
        Usuario usuario = new Usuario();
        usuario.setRol(Rol.ADMIN);
        when(usuarios.findByCorreoInstitucionalIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));

        var authorities = new SecurityConfig(null, usuarios).userAuthoritiesMapper("")
                .mapAuthorities(Set.of(oidcAuthority(Map.of("preferred_username", CORREO))));

        assertTrue(authorities.contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void asignaAdministradorConfiguradoAunqueLaCuentaSeCreeEnEstePrimerLogin() {
        var authorities = new SecurityConfig(null, usuarios).userAuthoritiesMapper(CORREO)
                .mapAuthorities(Set.of(oidcAuthority(Map.of("email", CORREO))));

        assertTrue(authorities.contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void asignaRolDeUsuarioAUnaCuentaInstitucionalNueva() {
        when(usuarios.findByCorreoInstitucionalIgnoreCase(CORREO)).thenReturn(Optional.empty());

        var authorities = new SecurityConfig(null, usuarios).userAuthoritiesMapper("")
                .mapAuthorities(Set.of(oidcAuthority(Map.of("email", CORREO))));

        assertTrue(authorities.contains(new SimpleGrantedAuthority("ROLE_USUARIO")));
    }

    private static OidcUserAuthority oidcAuthority(Map<String, Object> claims) {
        Instant now = Instant.now();
        Map<String, Object> idTokenClaims = new HashMap<>(claims);
        idTokenClaims.put("sub", "test-user");
        OidcIdToken idToken = new OidcIdToken(
                "test-token",
                now,
                now.plusSeconds(60),
                idTokenClaims);
        return new OidcUserAuthority(idToken);
    }
}
