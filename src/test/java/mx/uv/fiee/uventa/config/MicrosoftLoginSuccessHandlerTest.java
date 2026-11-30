package mx.uv.fiee.uventa.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.service.UsuarioService;
import mx.uv.fiee.uventa.validation.CorreoUv;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

@ExtendWith(MockitoExtension.class)
class MicrosoftLoginSuccessHandlerTest {

    @Mock UsuarioRepository usuarios;
    @Mock UsuarioService usuarioService;

    private MicrosoftLoginSuccessHandler handler;

    @BeforeEach
    void preparar() {
        handler = new MicrosoftLoginSuccessHandler(usuarios, usuarioService);
    }

    @Test
    void rechazaCuentaDeDominioNoInstitucional() throws Exception {
        var authentication = authentication(Map.of(
                "email", "persona@gmail.com",
                "given_name", "Persona",
                "family_name", "Ejemplo"));
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?acceso-denegado");
        verify(usuarioService, never()).provisionarDesdeMicrosoft(any(), any(), any(), any());
    }

    @Test
    void creaCuentaInstitucionalYDirigeAlPerfilCuandoFaltanDatos() throws Exception {
        String correo = "zs21022478@estudiantes.uv.mx";
        when(usuarios.findByCorreoInstitucionalIgnoreCase(correo)).thenReturn(Optional.empty());
        Usuario creado = new Usuario();
        creado.setTipoUsuario(TipoUsuario.ESTUDIANTE);
        when(usuarioService.provisionarDesdeMicrosoft(
                eq(correo), eq("Ana"), eq("Pérez"), any(CorreoUv.Info.class))).thenReturn(creado);
        when(usuarioService.perfilCompleto(creado)).thenReturn(false);
        var authentication = authentication(Map.of(
                "email", correo,
                "given_name", "Ana",
                "family_name", "Pérez"));
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertThat(response.getRedirectedUrl()).isEqualTo("/completar-registro");
        verify(usuarioService).provisionarDesdeMicrosoft(
                correo, "Ana", "Pérez", new CorreoUv.Info(CorreoUv.Tipo.ESTUDIANTE, "S21022478"));
    }

    private static OAuth2AuthenticationToken authentication(Map<String, Object> claims) {
        Instant ahora = Instant.now();
        var idToken = new OidcIdToken("token-test", ahora, ahora.plusSeconds(60), claimsWithSubject(claims));
        var authority = new OidcUserAuthority(idToken);
        var user = new DefaultOidcUser(List.of(authority), idToken);
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), "azure");
    }

    private static Map<String, Object> claimsWithSubject(Map<String, Object> claims) {
        var resultado = new java.util.HashMap<>(claims);
        resultado.put("sub", "usuario-test");
        return resultado;
    }
}
