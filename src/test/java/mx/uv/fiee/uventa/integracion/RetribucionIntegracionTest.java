package mx.uv.fiee.uventa.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import javax.imageio.ImageIO;
import mx.uv.fiee.uventa.dto.PublicacionForm;
import mx.uv.fiee.uventa.model.ActividadRetribucion;
import mx.uv.fiee.uventa.model.Condicion;
import mx.uv.fiee.uventa.model.EstadoSolicitudRetribucion;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.SolicitudRetribucion;
import mx.uv.fiee.uventa.model.TipoOferta;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.ActividadRetribucionRepository;
import mx.uv.fiee.uventa.repository.SolicitudRetribucionRepository;
import mx.uv.fiee.uventa.service.AlmacenImagenes;
import mx.uv.fiee.uventa.service.PublicacionService;
import mx.uv.fiee.uventa.service.RetribucionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;

class RetribucionIntegracionTest extends IntegracionBase {
    @Autowired private WebApplicationContext contexto;
    private MockMvc mvc;
    @Autowired private ActividadRetribucionRepository actividades;
    @Autowired private SolicitudRetribucionRepository solicitudes;
    @Autowired private PublicacionService publicacionesService;
    @Autowired private RetribucionService retribucionService;
    @Autowired private AlmacenImagenes almacen;

    @BeforeEach
    void prepararMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void evidenciaAprobadaDesbloqueaCupoYOtorgaInsignia() throws Exception {
        Usuario participante = usuario("retribucion");
        participante.setCupoPublicaciones(0);
        participante = usuarios.saveAndFlush(participante);
        String correo = participante.getCorreoInstitucional();
        Usuario administrador = usuario("admin-retribucion", Rol.ADMIN);
        ActividadRetribucion actividad = actividades.findByActivaTrueOrderByEjeAscTituloAsc().get(0);
        String urlEvidencia = null;

        try {
            mvc.perform(get("/retribucion").with(user(correo).roles("USUARIO")))
                    .andExpect(status().isOk())
                    .andExpect(view().name("retribucion/index"));
            mvc.perform(post("/retribucion/solicitar").with(user(correo).roles("USUARIO")).with(csrf())
                            .param("actividadId", actividad.getId().toString()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/retribucion"));

            SolicitudRetribucion solicitud = solicitudes.findFirstByUsuarioIdOrderByFechaCreacionDesc(participante.getId())
                    .orElseThrow();
            assertThat(solicitud.getFolio()).startsWith("FIEE-");
            MockMultipartFile evidencia = new MockMultipartFile(
                    "evidencia", "evidencia.png", "image/png", png());
            mvc.perform(multipart("/retribucion/{id}/evidencia", solicitud.getId())
                            .file(evidencia)
                            .param("nota", "Actividad realizada")
                            .with(user(correo).roles("USUARIO"))
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/retribucion"));

            solicitud = solicitudes.findById(solicitud.getId()).orElseThrow();
            assertThat(solicitud.getEstado()).isEqualTo(EstadoSolicitudRetribucion.EN_REVISION);
            urlEvidencia = solicitud.getEvidenciaUrl();
            mvc.perform(get("/admin/retribuciones").with(user(administrador.getCorreoInstitucional()).roles("ADMIN")))
                    .andExpect(status().isOk())
                    .andExpect(view().name("admin/retribuciones"));
            mvc.perform(post("/admin/retribuciones/{id}/aprobar", solicitud.getId())
                            .with(user(administrador.getCorreoInstitucional()).roles("ADMIN"))
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/admin/retribuciones"));

            Usuario actualizado = recargar(participante);
            assertThat(actualizado.getCupoPublicaciones()).isEqualTo(actividad.getPublicacionesOtorgadas());
            assertThat(actualizado.isColaboradorFiee()).isTrue();
            assertThat(actualizado.getRetribucionesCompletadas()).isEqualTo(1);
            assertThat(solicitudes.findById(solicitud.getId()).orElseThrow().getEstado())
                    .isEqualTo(EstadoSolicitudRetribucion.APROBADA);

            PublicacionForm form = new PublicacionForm();
            form.setTipo(TipoOferta.VENTA);
            form.setTitulo("Nueva publicación después de colaborar");
            form.setCategoriaId(categoria().getId());
            form.setDescripcion("El bloque renovado permite publicar.");
            form.setCondicion(Condicion.NUEVO);
            form.setPrecio(new BigDecimal("25.00"));
            publicacionesService.crear(correo, form, List.of());
            assertThat(recargar(participante).getPublicacionesConsumidas()).isEqualTo(1);
        } finally {
            if (urlEvidencia != null) almacen.borrar(urlEvidencia);
        }
    }

    @Test
    void administracionPuedeAgregarYDesactivarActividades() throws Exception {
        Usuario administrador = usuario("catalogo-admin", Rol.ADMIN);
        mvc.perform(get("/admin/retribuciones")
                        .with(user(administrador.getCorreoInstitucional()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/retribuciones"));

        mvc.perform(post("/admin/retribuciones/actividades")
                        .param("eje", "Comunidad")
                        .param("titulo", "Apoyo de prueba")
                        .param("descripcion", "Actividad de catálogo para prueba de integración.")
                        .param("areaResponsable", "Coordinación FIEE")
                        .param("instrucciones", "Acuerda los detalles con el área responsable.")
                        .param("publicacionesOtorgadas", "3")
                        .with(user(administrador.getCorreoInstitucional()).roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/retribuciones"));

        ActividadRetribucion actividad = retribucionService.todasLasActividades().stream()
                .filter(a -> a.getTitulo().equals("Apoyo de prueba"))
                .findFirst().orElseThrow();
        assertThat(actividad.isActiva()).isTrue();
        assertThat(actividad.getPublicacionesOtorgadas()).isEqualTo(3);

        mvc.perform(post("/admin/retribuciones/actividades/{id}/activa", actividad.getId())
                        .param("activa", "false")
                        .with(user(administrador.getCorreoInstitucional()).roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/retribuciones"));

        assertThat(retribucionService.actividades()).noneMatch(a -> a.getId().equals(actividad.getId()));
    }

    private static byte[] png() throws Exception {
        BufferedImage imagen = new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, "png", salida);
        return salida.toByteArray();
    }
}
