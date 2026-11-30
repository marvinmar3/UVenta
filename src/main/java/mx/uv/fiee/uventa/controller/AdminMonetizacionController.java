package mx.uv.fiee.uventa.controller;

import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.BannerForm;
import mx.uv.fiee.uventa.service.AdminService;
import mx.uv.fiee.uventa.service.BannerService;
import mx.uv.fiee.uventa.service.DestacadoService;
import mx.uv.fiee.uventa.service.MonetizacionException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminMonetizacionController {
    private final AdminService admin;
    private final DestacadoService destacados;
    private final BannerService banners;

    @ModelAttribute("reportesAbiertos")
    public long reportesAbiertos() {
        return admin.reportesAbiertos();
    }

    @GetMapping("/destacados")
    public String destacados(Model model) {
        model.addAttribute("seccion", "destacados");
        model.addAttribute("solicitudes", destacados.solicitudes());
        return "admin/destacados";
    }

    @PostMapping("/destacados/{id}/aprobar")
    public String aprobar(@PathVariable Long id, RedirectAttributes ra) {
        destacados.aprobar(id);
        ra.addFlashAttribute("exito", "Solicitud aprobada; la publicación ya tiene su periodo destacado.");
        return "redirect:/admin/destacados";
    }

    @PostMapping("/destacados/{id}/rechazar")
    public String rechazar(@PathVariable Long id, @RequestParam(required = false) String motivo,
                           RedirectAttributes ra) {
        destacados.rechazar(id, motivo);
        ra.addFlashAttribute("exito", "Solicitud rechazada.");
        return "redirect:/admin/destacados";
    }

    @GetMapping("/banners")
    public String listaBanners(@RequestParam(required = false) Long editar, Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", editar == null ? new BannerForm() : banners.formulario(editar));
        }
        return pintarBanners(model);
    }

    @PostMapping("/banners")
    public String guardarBanner(@Valid @ModelAttribute("form") BannerForm form, BindingResult br,
                                @RequestParam(name = "imagen", required = false) MultipartFile imagen,
                                Model model, RedirectAttributes ra) {
        if (br.hasErrors()) return pintarBanners(model);
        try {
            banners.guardar(form, imagen);
            ra.addFlashAttribute("exito", form.getId() == null ? "Banner creado." : "Banner actualizado.");
            return "redirect:/admin/banners";
        } catch (MonetizacionException ex) {
            model.addAttribute("errorGeneral", ex.getMessage());
            return pintarBanners(model);
        }
    }

    @PostMapping("/banners/{id}/activo")
    public String cambiarBanner(@PathVariable Long id, @RequestParam boolean activo, RedirectAttributes ra) {
        banners.cambiarActivo(id, activo);
        ra.addFlashAttribute("exito", activo ? "Banner activado." : "Banner desactivado.");
        return "redirect:/admin/banners";
    }

    @PostMapping("/banners/{id}/eliminar")
    public String eliminarBanner(@PathVariable Long id, RedirectAttributes ra) {
        banners.eliminar(id);
        ra.addFlashAttribute("exito", "Banner eliminado.");
        return "redirect:/admin/banners";
    }

    @ExceptionHandler(MonetizacionException.class)
    public String error(MonetizacionException ex, RedirectAttributes ra) {
        ra.addFlashAttribute("aviso", ex.getMessage());
        return "redirect:/admin";
    }

    private String pintarBanners(Model model) {
        model.addAttribute("seccion", "banners");
        model.addAttribute("banners", banners.todos());
        return "admin/banners";
    }
}
