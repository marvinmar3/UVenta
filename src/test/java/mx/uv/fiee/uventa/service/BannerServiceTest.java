package mx.uv.fiee.uventa.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDate;
import mx.uv.fiee.uventa.dto.BannerForm;
import mx.uv.fiee.uventa.repository.BannerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BannerServiceTest {
    @Mock BannerRepository banners;
    @Mock AlmacenImagenes almacen;
    @InjectMocks BannerService servicio;

    @Test
    void rechazaEnlacesQueNoSeanHttpOhttps() {
        BannerForm form = new BannerForm();
        form.setTitulo("Negocio local");
        form.setEnlaceUrl("javascript:alert(1)");
        form.setFechaInicio(LocalDate.now());
        form.setFechaFin(LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> servicio.guardar(form, null))
                .isInstanceOf(MonetizacionException.class)
                .hasMessageContaining("http:// o https://");
        verifyNoInteractions(banners, almacen);
    }

    @Test
    void rechazaPeriodosInvertidos() {
        BannerForm form = new BannerForm();
        form.setTitulo("Negocio local");
        form.setFechaInicio(LocalDate.now().plusDays(2));
        form.setFechaFin(LocalDate.now());

        assertThatThrownBy(() -> servicio.guardar(form, null))
                .isInstanceOf(MonetizacionException.class)
                .hasMessageContaining("fecha final");
        verifyNoInteractions(banners, almacen);
    }
}
