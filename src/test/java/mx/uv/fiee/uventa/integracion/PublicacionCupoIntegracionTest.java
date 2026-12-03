package mx.uv.fiee.uventa.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import mx.uv.fiee.uventa.dto.PublicacionForm;
import mx.uv.fiee.uventa.model.Condicion;
import mx.uv.fiee.uventa.model.Conversacion;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.TipoOferta;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.ConversacionRepository;
import mx.uv.fiee.uventa.service.CupoAgotadoException;
import mx.uv.fiee.uventa.service.PublicacionException;
import mx.uv.fiee.uventa.service.PublicacionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicacionCupoIntegracionTest extends IntegracionBase {
    @Autowired private PublicacionService servicio;
    @Autowired private ConversacionRepository conversaciones;
    @Autowired private WebApplicationContext contexto;
    private MockMvc mvc;

    @BeforeEach
    void prepararMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void bloqueaAlAgotarCupoYDevuelveSoloElBorradoDeCortesia() {
        Usuario vendedor = usuario("cupo");
        vendedor.setCupoPublicaciones(1);
        vendedor = usuarios.saveAndFlush(vendedor);
        String correo = vendedor.getCorreoInstitucional();
        PublicacionForm form = formulario(categoria().getId(), "Primera");

        Long id = servicio.crear(correo, form, List.of());
        assertThat(recargar(vendedor).getPublicacionesConsumidas()).isEqualTo(1);
        assertThatThrownBy(() -> servicio.crear(correo, formulario(categoria().getId(), "Segunda"),
                List.of())).isInstanceOf(CupoAgotadoException.class);

        servicio.cambiarEstado(id, correo, "eliminar");

        assertThat(recargar(vendedor).getPublicacionesConsumidas()).isZero();
    }

    @Test
    void unaConversacionImpideElReembolsoYRestringeEdicionDeTitulo() {
        Usuario vendedor = usuario("conversacion");
        vendedor.setCupoPublicaciones(3);
        vendedor = usuarios.saveAndFlush(vendedor);
        String correo = vendedor.getCorreoInstitucional();
        Long id = servicio.crear(correo, formulario(categoria().getId(), "Original"), List.of());
        Publicacion publicacion = publicaciones.findById(id).orElseThrow();
        Conversacion conversacion = new Conversacion();
        conversacion.setPublicacion(publicacion);
        conversacion.setInteresado(usuario("interesado"));
        conversaciones.saveAndFlush(conversacion);

        PublicacionForm edicion = servicio.formularioDe(id, correo);
        edicion.setTitulo("Título reciclado");
        assertThatThrownBy(() -> servicio.actualizar(id, correo, edicion, List.of(), List.of()))
                .isInstanceOf(PublicacionException.class)
                .hasMessageContaining("Solo puedes cambiar");

        servicio.cambiarEstado(id, correo, "eliminar");

        assertThat(recargar(vendedor).getPublicacionesConsumidas()).isEqualTo(1);
    }

    @Test
    void redirigeAlUsuarioAgotadoTantoEnGetComoEnPost() throws Exception {
        Usuario vendedor = usuario("agotado");
        vendedor.setCupoPublicaciones(0);
        usuarios.saveAndFlush(vendedor);
        var sesion = SecurityMockMvcRequestPostProcessors.user(vendedor.getCorreoInstitucional()).roles("USUARIO");

        mvc.perform(get("/publicar").with(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/retribucion"));
        mvc.perform(post("/publicar").with(sesion).with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/retribucion"));
        mvc.perform(get("/publicaciones/nueva").with(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/retribucion"));
        mvc.perform(post("/publicaciones/nueva").with(sesion)
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/retribucion"));
    }

    @Test
    void bloqueaCambiosDeTituloDespuesDeVeinticuatroHorasAunqueNoHayaChat() {
        Usuario vendedor = usuario("antiguo");
        Long id = servicio.crear(vendedor.getCorreoInstitucional(), formulario(categoria().getId(), "Título"), List.of());
        Publicacion publicacion = publicaciones.findById(id).orElseThrow();
        publicacion.setFechaPublicacion(Instant.now().minus(Duration.ofHours(25)));
        publicaciones.saveAndFlush(publicacion);

        PublicacionForm edicion = servicio.formularioDe(id, vendedor.getCorreoInstitucional());
        edicion.setTitulo("Nuevo título");

        assertThatThrownBy(() -> servicio.actualizar(id, vendedor.getCorreoInstitucional(), edicion, List.of(), List.of()))
                .isInstanceOf(PublicacionException.class)
                .hasMessageContaining("Solo puedes cambiar");
    }

    @Test
    void noDevuelveCupoAlPausarNiAlBorrarDespuesDeQuinceMinutos() {
        Usuario vendedor = usuario("sinreembolso");
        vendedor.setCupoPublicaciones(3);
        vendedor = usuarios.saveAndFlush(vendedor);
        String correo = vendedor.getCorreoInstitucional();
        Long id = servicio.crear(correo, formulario(categoria().getId(), "Antigua"), List.of());

        servicio.cambiarEstado(id, correo, "pausar");
        assertThat(recargar(vendedor).getPublicacionesConsumidas()).isEqualTo(1);
        servicio.cambiarEstado(id, correo, "activar");
        Publicacion publicacion = publicaciones.findById(id).orElseThrow();
        publicacion.setFechaPublicacion(Instant.now().minus(Duration.ofMinutes(16)));
        publicaciones.saveAndFlush(publicacion);

        servicio.cambiarEstado(id, correo, "eliminar");

        assertThat(recargar(vendedor).getPublicacionesConsumidas()).isEqualTo(1);
    }

    @Test
    void permiteEditarSoloDescripcionYPrecioDespuesDeIniciarConversacion() {
        Usuario vendedor = usuario("edicionpermitida");
        String correo = vendedor.getCorreoInstitucional();
        Long id = servicio.crear(correo, formulario(categoria().getId(), "Sin cambios"), List.of());
        Publicacion publicacion = publicaciones.findById(id).orElseThrow();
        Conversacion conversacion = new Conversacion();
        conversacion.setPublicacion(publicacion);
        conversacion.setInteresado(usuario("interesadoedicion"));
        conversaciones.saveAndFlush(conversacion);
        PublicacionForm edicion = servicio.formularioDe(id, correo);
        edicion.setDescripcion("Descripción actualizada sin cambiar identidad.");
        edicion.setPrecio(new BigDecimal("125.00"));

        servicio.actualizar(id, correo, edicion, List.of(), List.of());

        Publicacion actualizada = publicaciones.findById(id).orElseThrow();
        assertThat(actualizada.getTitulo()).isEqualTo("Sin cambios");
        assertThat(actualizada.getDescripcion()).isEqualTo("Descripción actualizada sin cambiar identidad.");
        assertThat(actualizada.getPrecio()).isEqualByComparingTo("125.00");
    }

    private static PublicacionForm formulario(Long categoriaId, String titulo) {
        PublicacionForm form = new PublicacionForm();
        form.setTipo(TipoOferta.VENTA);
        form.setTitulo(titulo);
        form.setCategoriaId(categoriaId);
        form.setDescripcion("Descripción de la publicación de prueba.");
        form.setCondicion(Condicion.NUEVO);
        form.setPrecio(new BigDecimal("100.00"));
        return form;
    }
}
