package mx.uv.fiee.uventa.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.CategoriaForm;
import mx.uv.fiee.uventa.service.AdminException;
import mx.uv.fiee.uventa.service.AdminService;
import mx.uv.fiee.uventa.service.RetribucionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Panel de administración. Todo lo que cuelga de /admin exige ROLE_ADMIN (ver SecurityConfig). */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService admin;
    private final RetribucionService retribucion;

    /** Contador del menú lateral: se calcula en cada pantalla del panel. */
    @ModelAttribute("reportesAbiertos")
    public long reportesAbiertos() {
        return admin.reportesAbiertos();
    }

    @ModelAttribute("retribucionesPendientes")
    public long retribucionesPendientes() {
        return retribucion.pendientesRevisionCount();
    }

    // ------------------------------------------------------------------ inicio

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("seccion", "inicio");
        model.addAttribute("e", admin.estadisticas());
        return "admin/inicio";
    }

    // ---------------------------------------------------------------- reportes

    @GetMapping("/reportes")
    public String reportes(@RequestParam(defaultValue = AdminService.ABIERTO) String estado, Model model) {
        model.addAttribute("seccion", "reportes");
        model.addAttribute("estadoSel", AdminService.ESTADOS_REPORTE.contains(estado) ? estado : AdminService.ABIERTO);
        model.addAttribute("conteo", admin.conteoReportes());
        model.addAttribute("reportes", admin.reportes(estado));
        return "admin/reportes";
    }

    @PostMapping("/reportes/{id}/descartar")
    public String descartar(@PathVariable Long id, @RequestParam(required = false) String nota,
                            Principal principal, RedirectAttributes ra) {
        ra.addFlashAttribute("exito", admin.descartarReporte(id, principal.getName(), nota));
        return "redirect:/admin/reportes";
    }

    @PostMapping("/reportes/{id}/ocultar")
    public String ocultarPorReporte(@PathVariable Long id, @RequestParam(required = false) String motivo,
                                    Principal principal, RedirectAttributes ra) {
        ra.addFlashAttribute("exito", admin.ocultarPorReporte(id, principal.getName(), motivo));
        return "redirect:/admin/reportes";
    }

    // ----------------------------------------------------------- publicaciones

    @GetMapping("/publicaciones")
    public String publicaciones(@RequestParam(required = false) String q,
                                @RequestParam(defaultValue = "todas") String filtro, Model model) {
        model.addAttribute("seccion", "publicaciones");
        model.addAttribute("q", q);
        model.addAttribute("filtro", filtro);
        model.addAttribute("publicaciones", admin.publicaciones(q, filtro));
        return "admin/publicaciones";
    }

    @PostMapping("/publicaciones/{id}/ocultar")
    public String ocultar(@PathVariable Long id, @RequestParam(required = false) String motivo,
                          Principal principal, RedirectAttributes ra,
                          @RequestHeader(value = "Referer", required = false) String referer) {
        ra.addFlashAttribute("exito", admin.ocultarPublicacion(id, principal.getName(), motivo));
        return volver(referer, "/admin/publicaciones");
    }

    @PostMapping("/publicaciones/{id}/restaurar")
    public String restaurar(@PathVariable Long id, Principal principal, RedirectAttributes ra,
                            @RequestHeader(value = "Referer", required = false) String referer) {
        ra.addFlashAttribute("exito", admin.restaurarPublicacion(id, principal.getName()));
        return volver(referer, "/admin/publicaciones");
    }

    @PostMapping("/publicaciones/{id}/eliminar")
    public String eliminar(@PathVariable Long id, @RequestParam(required = false) String motivo,
                           Principal principal, RedirectAttributes ra,
                           @RequestHeader(value = "Referer", required = false) String referer) {
        ra.addFlashAttribute("exito", admin.eliminarPublicacion(id, principal.getName(), motivo));
        return volver(referer, "/admin/publicaciones");
    }

    // ---------------------------------------------------------------- usuarios

    @GetMapping("/usuarios")
    public String usuarios(@RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "todos") String filtro,
                           Principal principal, Model model) {
        model.addAttribute("seccion", "usuarios");
        model.addAttribute("q", q);
        model.addAttribute("filtro", filtro);
        model.addAttribute("usuarios", admin.usuarios(q, filtro, principal.getName()));
        return "admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/activar")
    public String activar(@PathVariable Long id, Principal principal, RedirectAttributes ra,
                          @RequestHeader(value = "Referer", required = false) String referer) {
        ra.addFlashAttribute("exito", admin.activarUsuario(id, principal.getName()));
        return volver(referer, "/admin/usuarios");
    }

    @PostMapping("/usuarios/{id}/desactivar")
    public String desactivar(@PathVariable Long id, Principal principal, RedirectAttributes ra,
                             @RequestHeader(value = "Referer", required = false) String referer) {
        ra.addFlashAttribute("exito", admin.desactivarUsuario(id, principal.getName()));
        return volver(referer, "/admin/usuarios");
    }

    @PostMapping("/usuarios/{id}/rol")
    public String rol(@PathVariable Long id, Principal principal, RedirectAttributes ra,
                      @RequestHeader(value = "Referer", required = false) String referer) {
        ra.addFlashAttribute("exito", admin.cambiarRol(id, principal.getName()));
        return volver(referer, "/admin/usuarios");
    }

    // -------------------------------------------------------------- categorías

    @GetMapping("/categorias")
    public String categorias(@RequestParam(required = false) Long editar, Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", editar == null ? new CategoriaForm() : admin.formulario(editar));
        }
        return pintarCategorias(model);
    }

    @PostMapping("/categorias")
    public String guardarCategoria(@Valid @ModelAttribute("form") CategoriaForm form, BindingResult br,
                                   Model model, RedirectAttributes ra) {
        if (br.hasErrors()) return pintarCategorias(model);
        try {
            ra.addFlashAttribute("exito", admin.guardarCategoria(form));
        } catch (AdminException ex) {
            br.rejectValue("nombre", "repetido", ex.getMessage());
            return pintarCategorias(model);
        }
        return "redirect:/admin/categorias";
    }

    @PostMapping("/categorias/{id}/activa")
    public String cambiarCategoria(@PathVariable Long id, @RequestParam boolean activa, RedirectAttributes ra) {
        ra.addFlashAttribute("exito", admin.cambiarCategoria(id, activa));
        return "redirect:/admin/categorias";
    }

    // ------------------------------------------------------------------ ayudas

    /** Reglas de negocio no cumplidas: se avisa arriba de la lista en vez de mostrar una página de error. */
    @ExceptionHandler(AdminException.class)
    public String aviso(AdminException ex, HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("aviso", ex.getMessage());
        return volver(request.getHeader("Referer"), "/admin");
    }

    private String pintarCategorias(Model model) {
        model.addAttribute("seccion", "categorias");
        model.addAttribute("categorias", admin.categorias());
        return "admin/categorias";
    }

    /** Regresa a la misma lista (con sus filtros) o al detalle de la publicación; si no, a la sección indicada. */
    static String volver(String referer, String porDefecto) {
        String ruta = FavoritoController.volverA(referer);
        boolean valida = ruta.equals("/admin") || ruta.startsWith("/admin/") || ruta.startsWith("/admin?")
                || ruta.matches("/publicacion/\\d+");
        return "redirect:" + (valida ? ruta : porDefecto);
    }
}
