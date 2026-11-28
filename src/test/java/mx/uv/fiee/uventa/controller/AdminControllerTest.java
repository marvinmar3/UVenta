package mx.uv.fiee.uventa.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tras una acción del panel se regresa a la lista (con filtros) o al detalle, nunca a otro sitio. */
class AdminControllerTest {

    @Test
    void conservaLaListaConSusFiltros() {
        assertThat(AdminController.volver("http://localhost:8080/admin/usuarios?filtro=inactivos&q=ana", "/admin"))
                .isEqualTo("redirect:/admin/usuarios?filtro=inactivos&q=ana");
        assertThat(AdminController.volver("http://localhost:8080/admin", "/admin/usuarios")).isEqualTo("redirect:/admin");
    }

    @Test
    void regresaAlDetalleDeLaPublicacion() {
        assertThat(AdminController.volver("http://localhost:8080/publicacion/42", "/admin/publicaciones"))
                .isEqualTo("redirect:/publicacion/42");
    }

    @Test
    void cualquierOtraRutaUsaLaSeccionPorDefecto() {
        assertThat(AdminController.volver("http://localhost:8080/administracion-falsa", "/admin/usuarios"))
                .isEqualTo("redirect:/admin/usuarios");
        assertThat(AdminController.volver("https://sitio-malo.com/", "/admin/usuarios")).isEqualTo("redirect:/admin/usuarios");
        assertThat(AdminController.volver(null, "/admin/categorias")).isEqualTo("redirect:/admin/categorias");
        assertThat(AdminController.volver("http://localhost/publicacion/42/editar", "/admin")).isEqualTo("redirect:/admin");
    }
}
