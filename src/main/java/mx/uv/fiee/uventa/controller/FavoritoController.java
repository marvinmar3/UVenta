package mx.uv.fiee.uventa.controller;

import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.security.Principal;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.service.FavoritoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class FavoritoController {

    private final FavoritoService favoritos;

    @GetMapping("/favoritos")
    public String lista(Principal principal, Model model) {
        FavoritoService.MisFavoritos mf = favoritos.deUsuario(principal.getName());
        model.addAttribute("tarjetas", mf.disponibles());
        model.addAttribute("noDisponibles", mf.noDisponibles());
        model.addAttribute("favIds", favoritos.ids(principal.getName()));
        return "favoritos/index";
    }

    /** Corazón con JavaScript: responde JSON y no recarga la página. */
    @PostMapping(path = "/favoritos/{id}", headers = "X-Requested-With=fetch")
    @ResponseBody
    public Map<String, Object> marcarConJs(@PathVariable Long id, @RequestParam boolean guardar,
                                           Principal principal, HttpServletResponse respuesta) {
        respuesta.setHeader("Cache-Control", "no-store");
        return Map.of("favorito", favoritos.marcar(id, principal.getName(), guardar));
    }

    /** Corazón sin JavaScript: guarda y regresa a la página donde estaba. */
    @PostMapping("/favoritos/{id}")
    public String marcar(@PathVariable Long id, @RequestParam boolean guardar,
                         @RequestHeader(name = "Referer", required = false) String referer,
                         Principal principal) {
        favoritos.marcar(id, principal.getName(), guardar);
        return "redirect:" + volverA(referer);
    }

    @PostMapping("/favoritos/limpiar")
    public String limpiar(Principal principal, RedirectAttributes ra) {
        int n = favoritos.limpiarNoDisponibles(principal.getName());
        ra.addFlashAttribute("exito", n == 1 ? "Quitamos 1 publicación que ya no estaba disponible."
                : "Quitamos " + n + " publicaciones que ya no estaban disponibles.");
        return "redirect:/favoritos";
    }

    /** Solo la ruta del Referer (sin dominio) para no redirigir fuera del sitio. */
    static String volverA(String referer) {
        if (referer == null) return "/favoritos";
        try {
            URI u = URI.create(referer);
            String ruta = u.getRawPath();
            if (ruta == null || !ruta.startsWith("/") || ruta.startsWith("//")) return "/favoritos";
            return u.getRawQuery() == null ? ruta : ruta + "?" + u.getRawQuery();
        } catch (IllegalArgumentException e) {
            return "/favoritos";
        }
    }
}
