package mx.uv.fiee.uventa.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import mx.uv.fiee.uventa.dto.FiltroCatalogo;
import mx.uv.fiee.uventa.model.Banner;
import mx.uv.fiee.uventa.model.EstadoSolicitudDestacado;
import mx.uv.fiee.uventa.model.SolicitudDestacado;
import mx.uv.fiee.uventa.model.TipoOferta;
import mx.uv.fiee.uventa.repository.BannerRepository;
import mx.uv.fiee.uventa.repository.SolicitudDestacadoRepository;
import mx.uv.fiee.uventa.service.BannerService;
import mx.uv.fiee.uventa.service.CatalogoService;
import mx.uv.fiee.uventa.service.DestacadoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MonetizacionIntegracionTest extends IntegracionBase {
    @Autowired CatalogoService catalogo;
    @Autowired DestacadoService destacados;
    @Autowired SolicitudDestacadoRepository solicitudes;
    @Autowired BannerRepository bannerRepository;
    @Autowired BannerService bannerService;

    @Test
    void catalogoPriorizaDestacadosAunqueSeanMasAntiguos() {
        var usuario = usuario("catalogo");
        var destacado = publicacion(usuario);
        destacado.setTitulo("Destacada antigua");
        destacado.setFechaPublicacion(Instant.now().minusSeconds(86_400));
        destacado.setDestacadaHasta(Instant.now().plusSeconds(86_400));
        publicaciones.saveAndFlush(destacado);

        var reciente = publicacion(usuario);
        reciente.setTitulo("Reciente sin destacar");
        reciente.setFechaPublicacion(Instant.now());
        publicaciones.saveAndFlush(reciente);

        var pagina = catalogo.buscar(new FiltroCatalogo());

        assertThat(pagina.getContent()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(pagina.getContent().get(0).getId()).isEqualTo(destacado.getId());
        assertThat(pagina.getContent().get(0).isDestacada()).isTrue();
    }

    @Test
    void aprobarSolicitudExtiendeVigenciaYPersisteEstado() {
        var vendedor = usuario("destacado");
        var publicacion = publicacion(vendedor);
        Instant vigenciaAnterior = Instant.now().plusSeconds(86_400);
        publicacion.setDestacadaHasta(vigenciaAnterior);
        publicaciones.saveAndFlush(publicacion);

        SolicitudDestacado solicitud = new SolicitudDestacado();
        solicitud.setPublicacion(publicacion);
        solicitud.setUsuario(vendedor);
        solicitud.setDias(3);
        solicitud.setMonto(new BigDecimal("15.00"));
        solicitud.setReferencia("UV-PUB-" + publicacion.getId() + "-ABC234");
        solicitud.setComprobanteUrl("/uploads/comprobante.jpg");
        solicitud = solicitudes.saveAndFlush(solicitud);

        destacados.aprobar(solicitud.getId());

        assertThat(solicitudes.findById(solicitud.getId()).orElseThrow().getEstado())
                .isEqualTo(EstadoSolicitudDestacado.APROBADA);
        assertThat(recargar(publicacion).getDestacadaHasta()).isEqualTo(vigenciaAnterior.plusSeconds(3L * 86_400));
    }

    @Test
    void bannersSoloMuestranLosActivosDentroDeSuVigenciaEnOrden() {
        Banner segundo = banner("Segundo", 2, true);
        Banner primero = banner("Primero", 1, true);
        banner("Inactivo", 0, false);

        assertThat(bannerService.vigentes()).extracting(Banner::getId)
                .containsExactly(primero.getId(), segundo.getId());
    }

    private Banner banner(String titulo, int orden, boolean activo) {
        Banner banner = new Banner();
        banner.setTitulo(titulo);
        banner.setImagenUrl("/uploads/" + titulo.toLowerCase() + ".jpg");
        banner.setActivo(activo);
        banner.setFechaInicio(LocalDate.now().minusDays(1));
        banner.setFechaFin(LocalDate.now().plusDays(1));
        banner.setOrden(orden);
        return bannerRepository.saveAndFlush(banner);
    }
}
