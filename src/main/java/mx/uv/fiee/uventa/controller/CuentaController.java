package mx.uv.fiee.uventa.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.PasswordForm;
import mx.uv.fiee.uventa.dto.PerfilForm;
import mx.uv.fiee.uventa.repository.CarreraRepository;
import mx.uv.fiee.uventa.service.CuentaException;
import mx.uv.fiee.uventa.service.CuentaService;
import mx.uv.fiee.uventa.service.UsuarioService;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class CuentaController {

    private final CuentaService cuenta;
    private final UsuarioService usuarios;
    private final CarreraRepository carreras;

    @GetMapping("/cuenta")
    public String ver(Principal principal, Model model) {
        model.addAttribute("perfil", cuenta.formulario(principal.getName()));
        model.addAttribute("pass", new PasswordForm());
        return pagina(principal, model, null);
    }

    @PostMapping("/cuenta/perfil")
    public String guardarPerfil(@Valid @ModelAttribute("perfil") PerfilForm perfil, BindingResult br,
                                Principal principal, Model model, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                cuenta.actualizarPerfil(principal.getName(), perfil);
                ra.addFlashAttribute("exito", "Guardamos los cambios de tu perfil.");
                return "redirect:/cuenta";
            } catch (CuentaException e) {
                br.rejectValue(e.getCampo(), "cuenta", e.getMessage());
            }
        }
        model.addAttribute("pass", new PasswordForm());
        return pagina(principal, model, "perfil");
    }

    @PostMapping("/cuenta/password")
    public String cambiarPassword(@Valid @ModelAttribute("pass") PasswordForm pass, BindingResult br,
                                  Principal principal, Model model, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                cuenta.cambiarPassword(principal.getName(), pass);
                ra.addFlashAttribute("exito", "Tu contraseña se cambió correctamente.");
                return "redirect:/cuenta#seguridad";
            } catch (CuentaException e) {
                br.rejectValue(e.getCampo(), "cuenta", e.getMessage());
            }
        }
        // Nunca se regresan las contraseñas escritas a la página.
        pass.setActual(null);
        pass.setNueva(null);
        pass.setConfirmar(null);
        model.addAttribute("perfil", cuenta.formulario(principal.getName()));
        return pagina(principal, model, "seguridad");
    }

    @PostMapping("/cuenta/desactivar")
    public String desactivar(@RequestParam(name = "password", defaultValue = "") String password,
                             @RequestParam(name = "confirmo", defaultValue = "false") boolean confirmo,
                             Principal principal, Authentication auth, Model model,
                             HttpServletRequest req, HttpServletResponse res) {
        String error = null;
        if (!confirmo) {
            error = "Marca la casilla para confirmar que quieres desactivar tu cuenta.";
        } else {
            try {
                cuenta.desactivar(principal.getName(), password);
                new SecurityContextLogoutHandler().logout(req, res, auth);
                return "redirect:/login?desactivada";
            } catch (CuentaException e) {
                error = e.getMessage();
            }
        }
        model.addAttribute("errorDesactivar", error);
        model.addAttribute("perfil", cuenta.formulario(principal.getName()));
        model.addAttribute("pass", new PasswordForm());
        return pagina(principal, model, "peligro");
    }

    private String pagina(Principal principal, Model model, String seccion) {
        model.addAttribute("c", cuenta.vista(principal.getName()));
        model.addAttribute("carreras", carreras.findByActivaTrueOrderByNombreAsc());
        model.addAttribute("anios", usuarios.aniosEgreso());
        model.addAttribute("seccion", seccion);
        return "cuenta/index";
    }
}
