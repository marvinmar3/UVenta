package mx.uv.fiee.uventa.controller;

import java.security.Principal;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.service.DestacadoService;
import mx.uv.fiee.uventa.service.MonetizacionException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class DestacadoController {
    private final DestacadoService destacados;

    @Value("${uventa.pago.banco}")
    private String banco;

    @Value("${uventa.pago.clabe}")
    private String clabe;

    @Value("${uventa.pago.titular}")
    private String titular;

    @GetMapping("/publicaciones/{id}/destacar")
    public String formulario(@PathVariable Long id, Principal principal, Model model) {
        model.addAttribute("publicacionId", id);
        model.addAttribute("tituloPublicacion", destacados.tituloPublicacionPropiaActiva(id, principal.getName()));
        model.addAttribute("planes", destacados.planes());
        model.addAttribute("referencia", destacados.generarReferencia(id));
        model.addAttribute("banco", banco);
        model.addAttribute("clabe", clabe);
        model.addAttribute("titular", titular);
        return "publicacion/solicitar-destacado";
    }

    @PostMapping("/publicaciones/{id}/destacar")
    public String solicitar(@PathVariable Long id, @RequestParam int dias,
                            @RequestParam String referencia,
                            @RequestParam(name = "comprobante", required = false) MultipartFile comprobante,
                            Principal principal, RedirectAttributes ra) {
        destacados.solicitar(id, principal.getName(), dias, referencia, comprobante);
        ra.addFlashAttribute("exito", "Recibimos tu comprobante. La solicitud quedó en revisión.");
        return "redirect:/mis-publicaciones";
    }

    @ExceptionHandler(MonetizacionException.class)
    public String error(MonetizacionException ex, org.springframework.web.context.request.WebRequest request,
                        RedirectAttributes ra) {
        ra.addFlashAttribute("aviso", ex.getMessage());
        String referer = request.getHeader("Referer");
        return "redirect:" + (referer != null && referer.matches(".*/publicaciones/\\d+/destacar(?:\\?.*)?")
                ? referer.substring(referer.indexOf("/publicaciones/"))
                : "/mis-publicaciones");
    }
}
