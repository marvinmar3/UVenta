package mx.uv.fiee.uventa.controller;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.model.ActividadRetribucion;
import mx.uv.fiee.uventa.service.RetribucionException;
import mx.uv.fiee.uventa.service.RetribucionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/retribucion")
@RequiredArgsConstructor
public class RetribucionController {
    private final RetribucionService retribucion;

    @GetMapping
    public String inicio(Principal principal, Model model) {
        List<ActividadRetribucion> actividades = retribucion.actividades();
        Map<String, List<ActividadRetribucion>> porEje = actividades.stream()
                .collect(Collectors.groupingBy(ActividadRetribucion::getEje, LinkedHashMap::new, Collectors.toList()));
        model.addAttribute("cupo", retribucion.cupo(principal.getName()));
        model.addAttribute("actividadesPorEje", porEje);
        model.addAttribute("solicitud", retribucion.solicitudActual(principal.getName()).orElse(null));
        return "retribucion/index";
    }

    @PostMapping("/solicitar")
    public String solicitar(@RequestParam Long actividadId, Principal principal, RedirectAttributes ra) {
        String folio = retribucion.solicitar(principal.getName(), actividadId);
        ra.addFlashAttribute("exito", "Solicitud " + folio + " creada. Revisa las instrucciones y sube tu evidencia.");
        return "redirect:/retribucion";
    }

    @PostMapping("/{id}/evidencia")
    public String evidencia(@PathVariable Long id, @RequestParam("evidencia") MultipartFile evidencia,
                            @RequestParam(required = false) String nota, Principal principal,
                            RedirectAttributes ra) {
        retribucion.subirEvidencia(id, principal.getName(), evidencia, nota);
        ra.addFlashAttribute("exito", "Evidencia enviada. La administración revisará tu solicitud.");
        return "redirect:/retribucion";
    }

    @ExceptionHandler(RetribucionException.class)
    public String error(RetribucionException ex, RedirectAttributes ra) {
        ra.addFlashAttribute("aviso", ex.getMessage());
        return "redirect:/retribucion";
    }
}
