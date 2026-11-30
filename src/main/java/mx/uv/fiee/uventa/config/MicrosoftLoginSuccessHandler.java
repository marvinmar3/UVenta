package mx.uv.fiee.uventa.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.service.MatriculaDuplicadaException;
import mx.uv.fiee.uventa.service.UsuarioService;
import mx.uv.fiee.uventa.validation.CorreoUv;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MicrosoftLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UsuarioRepository usuarios;
    private final UsuarioService usuarioService;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication)
            throws IOException, ServletException {
        OidcUser microsoftUser = (OidcUser) authentication.getPrincipal();
        String correo = obtenerCorreo(microsoftUser);

        CorreoUv.Info informacion = CorreoUv.analizar(correo).orElse(null);
        if (informacion == null) {
            rechazar(request, response, authentication, "/login?acceso-denegado");
            return;
        }

        Usuario usuario = usuarios.findByCorreoInstitucionalIgnoreCase(correo).orElse(null);
        if (usuario != null && !usuario.isActivo()) {
            rechazar(request, response, authentication, "/login?inactiva");
            return;
        }

        String[] nombre = obtenerNombre(microsoftUser);
        if (nombre == null) {
            rechazar(request, response, authentication, "/login?datos-microsoft-incompletos");
            return;
        }

        try {
            usuario = usuarioService.provisionarDesdeMicrosoft(
                    correo, nombre[0], nombre[1], informacion);
        } catch (MatriculaDuplicadaException ex) {
            rechazar(request, response, authentication, "/login?matricula-registrada");
            return;
        }

        response.sendRedirect(usuarioService.perfilCompleto(usuario)
                ? "/catalogo" : "/completar-registro");
    }

    private String obtenerCorreo(OidcUser microsoftUser) {
        String correo = microsoftUser.getEmail();
        if (correo == null || correo.isBlank()) {
            correo = microsoftUser.getPreferredUsername();
        }
        return correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
    }

    private String[] obtenerNombre(OidcUser microsoftUser) {
        Map<String, Object> claims = microsoftUser.getClaims();
        String nombre = claim(claims, "given_name");
        String apellidos = claim(claims, "family_name");
        String nombreCompleto = claim(claims, "name");

        if (nombreCompleto != null && (nombre == null || apellidos == null)) {
            String[] partes = nombreCompleto.trim().split("\\s+", 2);
            if (nombre == null && partes.length > 1 && apellidos != null
                    && nombreCompleto.endsWith(apellidos)) {
                nombre = nombreCompleto.substring(0, nombreCompleto.length() - apellidos.length()).trim();
            } else if (nombre == null && partes.length > 0) {
                nombre = partes[0];
            }
            if (apellidos == null && nombre != null
                    && nombreCompleto.regionMatches(true, 0, nombre, 0, nombre.length())) {
                apellidos = nombreCompleto.substring(nombre.length()).trim();
            } else if (apellidos == null && partes.length > 1) {
                apellidos = partes[1];
            }
        }
        if (nombre == null || apellidos == null) return null;
        return new String[] {nombre, apellidos};
    }

    private String claim(Map<String, Object> claims, String name) {
        Object value = claims.get(name);
        return value instanceof String text && !text.isBlank() ? text.trim() : null;
    }

    private void rechazar(HttpServletRequest request, HttpServletResponse response,
                          Authentication authentication, String destino) throws IOException {
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        response.sendRedirect(destino);
    }
}