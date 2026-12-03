package mx.uv.fiee.uventa.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.util.UUID;
import mx.uv.fiee.uventa.model.Carrera;
import mx.uv.fiee.uventa.model.Condicion;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.TipoOferta;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CarreraRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Seguridad de rutas con la cadena de filtros real de Spring Security, los controladores,
 * las plantillas Thymeleaf y PostgreSQL (cada prueba se revierte al terminar).
 */
class SeguridadRutasTest extends IntegracionBase {

    @Autowired WebApplicationContext contexto;
    @Autowired CarreraRepository carreras;

    MockMvc mvc;
    Usuario adm;
    Usuario normal;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        adm = usuario("admin", Rol.ADMIN);
        normal = usuario("normal");
    }

    private RequestPostProcessor comoAdmin() {
        return user(adm.getCorreoInstitucional()).roles("ADMIN");
    }

    private RequestPostProcessor comoUsuario() {
        return user(normal.getCorreoInstitucional()).roles("USUARIO");
    }

    // ------------------------------------------------------------- anónimos

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/anunciate", "/css/uventa.css", "/img/logo.svg"})
    void paginasPublicasNoPidenSesion(String ruta) throws Exception {
        mvc.perform(get(ruta)).andExpect(status().isOk());
    }

    @Test
    void loginSoloOfreceMicrosoftYNoExisteRegistroLocal() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Iniciar sesión con Microsoft")))
                .andExpect(content().string(containsString("¿Representas una empresa o negocio local? Anúnciate en UVenta")))
                .andExpect(content().string(containsString("href=\"/anunciate\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("name=\"password\""))));

        mvc.perform(get("/registro"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void portadaExplicaElAccesoMicrosoftYOfrecePublicidadPublica() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Inicia sesión con Microsoft")))
                .andExpect(content().string(containsString("Sin contraseñas extra ni códigos por correo")))
                .andExpect(content().string(containsString("Para empresas / Anúnciate")))
                .andExpect(content().string(containsString("No necesitas una cuenta UV")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Regístrate con tu correo"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/catalogo", "/publicar", "/mis-publicaciones", "/favoritos", "/chat", "/cuenta",
                            "/retribucion", "/admin", "/admin/reportes", "/admin/usuarios", "/admin/retribuciones"})
    void rutasPrivadasMandanAlLogin(String ruta) throws Exception {
        mvc.perform(get(ruta))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    // -------------------------------------------------------- usuario normal

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/admin/reportes", "/admin/publicaciones", "/admin/usuarios", "/admin/categorias",
                            "/admin/destacados", "/admin/banners", "/admin/retribuciones"})
    void unUsuarioNormalNoEntraAlPanel(String ruta) throws Exception {
        mvc.perform(get(ruta).with(comoUsuario())).andExpect(status().isForbidden());
    }

    @Test
    void unUsuarioNormalNoPuedeEjecutarAccionesDeAdmin() throws Exception {
        Publicacion p = publicacion(usuario("vendedor"));
        mvc.perform(post("/admin/publicaciones/{id}/ocultar", p.getId()).with(comoUsuario()).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/usuarios/{id}/rol", normal.getId()).with(comoUsuario()).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(recargar(p).isOcultaPorModeracion()).isFalse();
        assertThat(recargar(normal).getRol()).isEqualTo(Rol.USUARIO);
    }

    @Test
    void perfilIncompletoDebeCompletarseAntesDePublicar() throws Exception {
        Usuario estudiante = new Usuario();
        estudiante.setNombre("Estudiante");
        estudiante.setApellidos("Prueba");
        estudiante.setCorreoInstitucional("alumno-" + UUID.randomUUID().toString().substring(0, 8)
                + "@estudiantes.uv.mx");
        estudiante.setTipoUsuario(TipoUsuario.ESTUDIANTE);
        estudiante.setCorreoVerificado(true);
        estudiante = usuarios.saveAndFlush(estudiante);

        mvc.perform(get("/publicar").with(user(estudiante.getCorreoInstitucional()).roles("USUARIO")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/completar-registro?requerido=true"));
        mvc.perform(post("/publicacion/1/contactar").with(user(estudiante.getCorreoInstitucional()).roles("USUARIO"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/completar-registro?requerido=true"));

        mvc.perform(get("/completar-registro").with(user(estudiante.getCorreoInstitucional()).roles("USUARIO")))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/completar-registro"))
                .andExpect(content().string(containsString("readonly")));
        mvc.perform(get("/anunciate").with(user(estudiante.getCorreoInstitucional()).roles("USUARIO")))
                .andExpect(status().isOk())
                .andExpect(view().name("publicidad/anunciate"))
                .andExpect(content().string(containsString("href=\"/\"")))
                .andExpect(content().string(containsString("uventauv@gmail.com")));

        Carrera carrera = carreras.findByActivaTrueOrderByNombreAsc().get(0);
        mvc.perform(post("/completar-registro")
                        .param("idCarrera", carrera.getId().toString())
                        .param("telefono", "")
                        .with(user(estudiante.getCorreoInstitucional()).roles("USUARIO"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalogo?perfil-completado"));

        Usuario actualizado = usuarios.findById(estudiante.getId()).orElseThrow();
        assertThat(actualizado.getCarrera().getId()).isEqualTo(carrera.getId());
        assertThat(actualizado.getTelefono()).isNull();
        mvc.perform(get("/publicar").with(user(estudiante.getCorreoInstitucional()).roles("USUARIO")))
                .andExpect(status().isOk());
    }

    @Test
    void unUsuarioNormalNoVeElEnlaceDeAdministracion() throws Exception {
        mvc.perform(get("/cuenta").with(comoUsuario()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("esAdmin", false));
    }

    @Test
    void misPublicacionesRenderizaLasAccionesDeUnaPublicacionActiva() throws Exception {
        Publicacion p = new Publicacion();
        p.setUsuario(normal);
        p.setCategoria(categoria());
        p.setTipo(TipoOferta.VENTA);
        p.setTitulo("Libro de prueba");
        p.setDescripcion("Descripción de prueba.");
        p.setPrecio(new BigDecimal("150.00"));
        p.setCondicion(Condicion.NUEVO);
        p.setEstado(EstadoPublicacion.ACTIVA);
        publicaciones.saveAndFlush(p);

        mvc.perform(get("/mis-publicaciones").with(comoUsuario()))
                .andExpect(status().isOk())
                .andExpect(view().name("publicacion/mis-publicaciones"))
                .andExpect(content().string(containsString(TipoOferta.VENTA.getFinalizador())))
                .andExpect(content().string(containsString("Destacar")));
    }

    // ------------------------------------------------------------ administrador

    @Test
    void elAdminVeTodasLasPantallasDelPanel() throws Exception {
        Publicacion p = publicacion(normal);
        reporte(usuario("reportante"), p, "Posible fraude o estafa");

        mvc.perform(get("/admin").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/inicio"))
                .andExpect(model().attribute("esAdmin", true));
        mvc.perform(get("/admin/reportes").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/reportes"));
        mvc.perform(get("/admin/reportes").param("estado", "RESUELTO").with(comoAdmin()))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/publicaciones").param("filtro", "reportadas").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/publicaciones"));
        mvc.perform(get("/admin/usuarios").param("q", "integración").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/usuarios"));
        mvc.perform(get("/admin/categorias").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/categorias"));
        mvc.perform(get("/admin/destacados").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/destacados"));
        mvc.perform(get("/admin/banners").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/banners"));
        mvc.perform(get("/admin/retribuciones").with(comoAdmin()))
                .andExpect(status().isOk()).andExpect(view().name("admin/retribuciones"));
        mvc.perform(get("/admin/categorias").param("editar", categoria().getId().toString()).with(comoAdmin()))
                .andExpect(status().isOk());
    }

    @Test
    void lasAccionesSinTokenCsrfSeRechazan() throws Exception {
        mvc.perform(post("/admin/usuarios/{id}/desactivar", normal.getId()).with(comoAdmin()))
                .andExpect(status().isForbidden());
        assertThat(recargar(normal).isActivo()).isTrue();
    }

    @Test
    void elAdminOcultaUnaPublicacionDesdeElPanel() throws Exception {
        Publicacion p = publicacion(normal);
        mvc.perform(post("/admin/publicaciones/{id}/ocultar", p.getId())
                        .param("motivo", "Artículo prohibido")
                        .header("Referer", "http://localhost/admin/publicaciones?filtro=todas")
                        .with(comoAdmin()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/publicaciones?filtro=todas"))
                .andExpect(flash().attributeExists("exito"));

        Publicacion oculta = recargar(p);
        assertThat(oculta.isOcultaPorModeracion()).isTrue();
        assertThat(oculta.getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);

        // El dueño ve el aviso y ya no puede reactivarla.
        mvc.perform(get("/publicacion/{id}", p.getId()).with(user(normal.getCorreoInstitucional()).roles("USUARIO")))
                .andExpect(status().isOk());
        mvc.perform(post("/publicacion/{id}/estado", p.getId()).param("accion", "activar")
                        .with(user(normal.getCorreoInstitucional()).roles("USUARIO")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(recargar(p).getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);
    }

    @Test
    void unaReglaIncumplidaRegresaConAvisoEnVezDeError() throws Exception {
        mvc.perform(post("/admin/usuarios/{id}/desactivar", adm.getId())
                        .header("Referer", "http://localhost/admin/usuarios")
                        .with(comoAdmin()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attributeExists("aviso"));
        assertThat(recargar(adm).isActivo()).isTrue();
    }

    @Test
    void unRefererExternoNoSeUsaParaRedirigir() throws Exception {
        mvc.perform(post("/admin/usuarios/{id}/desactivar", normal.getId())
                        .header("Referer", "https://sitio-malo.com/admin/robar")
                        .with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/robar"));   // solo se conserva la ruta, nunca el dominio
        mvc.perform(post("/admin/usuarios/{id}/activar", normal.getId())
                        .header("Referer", "https://sitio-malo.com/")
                        .with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/usuarios"));
    }

    @Test
    void categoriaConErroresVuelveAlFormulario() throws Exception {
        mvc.perform(post("/admin/categorias").param("nombre", "").param("icono", "no-valido")
                        .with(comoAdmin()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/categorias"))
                .andExpect(model().attributeHasFieldErrors("form", "nombre", "icono"));
        mvc.perform(post("/admin/categorias").param("nombre", categoria().getNombre()).param("icono", "bi-book")
                        .with(comoAdmin()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "nombre"));
    }

}
