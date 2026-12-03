package mx.uv.fiee.uventa.service;

import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.BannerForm;
import mx.uv.fiee.uventa.model.Banner;
import mx.uv.fiee.uventa.repository.BannerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class BannerService {
    private static final ZoneId ZONA_UV = ZoneId.of("America/Mexico_City");

    private final BannerRepository banners;
    private final AlmacenImagenes almacen;

    @Transactional(readOnly = true)
    public List<Banner> vigentes() {
        LocalDate hoy = LocalDate.now(ZONA_UV);
        return banners.findByActivoTrueAndFechaInicioLessThanEqualAndFechaFinGreaterThanEqualOrderByOrdenAsc(hoy, hoy);
    }

    @Transactional(readOnly = true)
    public List<Banner> todos() {
        return banners.findAllByOrderByOrdenAscFechaCreacionDesc();
    }

    @Transactional(readOnly = true)
    public BannerForm formulario(Long id) {
        Banner banner = banners.findById(id)
                .orElseThrow(() -> new MonetizacionException("No encontramos ese banner."));
        BannerForm form = new BannerForm();
        form.setId(banner.getId());
        form.setTitulo(banner.getTitulo());
        form.setEnlaceUrl(banner.getEnlaceUrl());
        form.setFechaInicio(banner.getFechaInicio());
        form.setFechaFin(banner.getFechaFin());
        form.setOrden(banner.getOrden());
        return form;
    }

    @Transactional
    public void guardar(BannerForm form, MultipartFile imagen) {
        validar(form);
        Banner banner = form.getId() == null ? new Banner() : banners.findById(form.getId())
                .orElseThrow(() -> new MonetizacionException("No encontramos ese banner."));
        String anterior = banner.getImagenUrl();
        String nueva = null;
        if (imagen != null && !imagen.isEmpty()) {
            try {
                nueva = almacen.guardar(imagen);
            } catch (PublicacionException ex) {
                throw new MonetizacionException(ex.getMessage());
            }
        } else if (banner.getId() == null) {
            throw new MonetizacionException("Selecciona una imagen JPG, PNG, WEBP, GIF, BMP o HEIC de máximo 5 MB.");
        }

        banner.setTitulo(form.getTitulo().trim());
        banner.setEnlaceUrl(limpiar(form.getEnlaceUrl()));
        banner.setFechaInicio(form.getFechaInicio());
        banner.setFechaFin(form.getFechaFin());
        banner.setOrden(form.getOrden());
        if (nueva != null) banner.setImagenUrl(nueva);
        try {
            banners.saveAndFlush(banner);
        } catch (RuntimeException ex) {
            if (nueva != null) almacen.borrar(nueva);
            throw ex;
        }
        if (nueva != null && anterior != null) almacen.borrar(anterior);
    }

    @Transactional
    public void cambiarActivo(Long id, boolean activo) {
        Banner banner = banners.findById(id)
                .orElseThrow(() -> new MonetizacionException("No encontramos ese banner."));
        banner.setActivo(activo);
        banners.save(banner);
    }

    @Transactional
    public void eliminar(Long id) {
        Banner banner = banners.findById(id)
                .orElseThrow(() -> new MonetizacionException("No encontramos ese banner."));
        banners.delete(banner);
        banners.flush();
        almacen.borrar(banner.getImagenUrl());
    }

    private static void validar(BannerForm form) {
        if (form.getTitulo() == null || form.getTitulo().isBlank() || form.getTitulo().trim().length() > 160) {
            throw new MonetizacionException("El título es obligatorio y no puede superar 160 caracteres.");
        }
        if (form.getFechaInicio() == null || form.getFechaFin() == null
                || form.getFechaFin().isBefore(form.getFechaInicio())) {
            throw new MonetizacionException("La fecha final debe ser igual o posterior a la fecha inicial.");
        }
        if (form.getOrden() < 0) throw new MonetizacionException("El orden no puede ser negativo.");
        String enlace = limpiar(form.getEnlaceUrl());
        if (enlace != null) {
            if (enlace.length() > 1000) throw new MonetizacionException("El enlace no puede superar 1000 caracteres.");
            try {
                URI uri = URI.create(enlace);
                if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                        || uri.getHost() == null) throw new IllegalArgumentException();
            } catch (IllegalArgumentException ex) {
                throw new MonetizacionException("El enlace debe comenzar con http:// o https:// y tener un dominio válido.");
            }
        }
    }

    private static String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
