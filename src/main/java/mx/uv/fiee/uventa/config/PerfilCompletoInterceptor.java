package mx.uv.fiee.uventa.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.service.UsuarioService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class PerfilCompletoInterceptor implements HandlerInterceptor {

    private final UsuarioService usuarios;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String contextPath = request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.substring(contextPath.length());
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || !requierePerfilCompleto(path)
                || usuarios.perfilCompleto(authentication.getName())) {
            return true;
        }

        response.sendRedirect(request.getContextPath() + "/completar-registro?requerido=true");
        return false;
    }

    private boolean requierePerfilCompleto(String uri) {
        return uri.equals("/publicar")
                || uri.startsWith("/publicar/")
                || uri.equals("/chat")
                || uri.startsWith("/chat/")
                || uri.matches("/publicacion/[^/]+/contactar");
    }
}
