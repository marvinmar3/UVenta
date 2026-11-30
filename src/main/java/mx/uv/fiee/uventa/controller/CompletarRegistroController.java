package mx.uv.fiee.uventa.controller;

import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.CompletarRegistroForm;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CarreraRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.service.CuentaException;
import mx.uv.fiee.uventa.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class CompletarRegistroController {

    private final UsuarioRepository usuarios;
    private final CarreraRepository carreras;
    private final UsuarioService usuarioService;

    @GetMapping("/completar-registro")
    public String mostrar(Principal principal,
                          @RequestParam(defaultValue = "false") boolean requerido,
                          Model model) {
        Usuario usuario = usuario(principal);
        if (usuarioService.perfilCompleto(usuario)) return "redirect:/catalogo";

        model.addAttribute("usuario", usuario);
        model.addAttribute("form", new CompletarRegistroForm());
        model.addAttribute("carreras", carreras.findByActivaTrueOrderByNombreAsc());
        model.addAttribute("aniosEgreso", usuarioService.aniosEgreso());
        model.addAttribute("requiereCompletar", requerido);
        return "auth/completar-registro";
    }

    @PostMapping("/completar-registro")
    public String completar(Principal principal,
                            @Valid @ModelAttribute("form") CompletarRegistroForm formulario,
                            BindingResult errores,
                            Model model) {
        Usuario usuario = usuario(principal);
        if (!errores.hasErrors()) {
            try {
                usuarioService.completarPerfil(usuario.getCorreoInstitucional(), formulario);
                return "redirect:/catalogo?perfil-completado";
            } catch (CuentaException ex) {
                errores.rejectValue(ex.getCampo(), "perfil.invalido", ex.getMessage());
            }
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("carreras", carreras.findByActivaTrueOrderByNombreAsc());
        model.addAttribute("aniosEgreso", usuarioService.aniosEgreso());
        model.addAttribute("requiereCompletar", true);
        return "auth/completar-registro";
    }

    private Usuario usuario(Principal principal) {
        return usuarios.findByCorreoInstitucionalIgnoreCase(principal.getName())
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta institucional."));
    }
}
