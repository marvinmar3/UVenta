package mx.uv.fiee.uventa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.EstadoSolicitudDestacado;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.SolicitudDestacado;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.SolicitudDestacadoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class DestacadoServiceTest {
    @Mock SolicitudDestacadoRepository solicitudes;
    @Mock PublicacionRepository publicaciones;
    @Mock AlmacenImagenes almacen;
    @InjectMocks DestacadoService servicio;

    @Test
    void creaSolicitudConElPlanYReferenciaCorrespondientes() {
        Usuario usuario = new Usuario();
        usuario.setCorreoInstitucional("persona@uv.mx");
        Publicacion publicacion = new Publicacion();
        publicacion.setId(42L);
        publicacion.setUsuario(usuario);
        publicacion.setEstado(EstadoPublicacion.ACTIVA);
        when(publicaciones.findById(42L)).thenReturn(Optional.of(publicacion));
        when(solicitudes.existsByPublicacion_IdAndEstado(42L, EstadoSolicitudDestacado.PENDIENTE)).thenReturn(false);
        when(solicitudes.existsByReferencia("UV-PUB-42-ABC234")).thenReturn(false);
        when(almacen.guardar(any())).thenReturn("/uploads/comprobante.jpg");

        servicio.solicitar(42L, "persona@uv.mx", 3, "UV-PUB-42-ABC234",
                new MockMultipartFile("comprobante", "pago.png", "image/png", new byte[]{1}));

        ArgumentCaptor<SolicitudDestacado> solicitud = ArgumentCaptor.forClass(SolicitudDestacado.class);
        verify(solicitudes).saveAndFlush(solicitud.capture());
        assertThat(solicitud.getValue().getDias()).isEqualTo(3);
        assertThat(solicitud.getValue().getMonto()).hasToString("15.00");
        assertThat(solicitud.getValue().getReferencia()).isEqualTo("UV-PUB-42-ABC234");
        assertThat(solicitud.getValue().getEstado()).isEqualTo(EstadoSolicitudDestacado.PENDIENTE);
    }

    @Test
    void aprobarExtiendeDesdeLaVigenciaExistenteYNoDesdeAhora() {
        Instant vigencia = Instant.now().plusSeconds(86_400);
        Publicacion publicacion = new Publicacion();
        publicacion.setDestacadaHasta(vigencia);
        SolicitudDestacado solicitud = new SolicitudDestacado();
        solicitud.setPublicacion(publicacion);
        solicitud.setDias(7);
        when(solicitudes.findByIdForUpdate(5L)).thenReturn(Optional.of(solicitud));

        servicio.aprobar(5L);

        assertThat(publicacion.getDestacadaHasta()).isEqualTo(vigencia.plusSeconds(7L * 86_400));
        assertThat(solicitud.getEstado()).isEqualTo(EstadoSolicitudDestacado.APROBADA);
        assertThat(solicitud.getFechaResolucion()).isNotNull();
        verify(solicitudes).save(solicitud);
    }

    @Test
    void noPermiteAprobarDosVecesUnaSolicitud() {
        SolicitudDestacado solicitud = new SolicitudDestacado();
        solicitud.setEstado(EstadoSolicitudDestacado.APROBADA);
        when(solicitudes.findByIdForUpdate(5L)).thenReturn(Optional.of(solicitud));

        assertThatThrownBy(() -> servicio.aprobar(5L))
                .isInstanceOf(MonetizacionException.class)
                .hasMessageContaining("ya fue resuelta");
    }
}
