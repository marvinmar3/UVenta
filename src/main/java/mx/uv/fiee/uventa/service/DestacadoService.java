package mx.uv.fiee.uventa.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.EstadoSolicitudDestacado;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.SolicitudDestacado;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.SolicitudDestacadoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
@RequiredArgsConstructor
public class DestacadoService {
    public record Plan(int dias, BigDecimal monto) {}

    private static final List<Plan> PLANES = List.of(
            new Plan(3, new BigDecimal("15.00")),
            new Plan(7, new BigDecimal("25.00")));
    private static final char[] CODIGOS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern CODIGO = Pattern.compile("[A-Z0-9]{6}");

    private final SolicitudDestacadoRepository solicitudes;
    private final PublicacionRepository publicaciones;
    private final AlmacenImagenes almacen;

    public List<Plan> planes() {
        return PLANES;
    }

    @Transactional(readOnly = true)
    public String tituloPublicacionPropiaActiva(Long publicacionId, String correo) {
        Publicacion publicacion = publicacionPropiaActiva(publicacionId, correo);
        exigirNoDestacada(publicacion);
        return publicacion.getTitulo();
    }

    public String generarReferencia(Long publicacionId) {
        StringBuilder codigo = new StringBuilder(6);
        for (int i = 0; i < 6; i++) codigo.append(CODIGOS[RANDOM.nextInt(CODIGOS.length)]);
        return "UV-PUB-" + publicacionId + "-" + codigo;
    }

    @Transactional(readOnly = true)
    public Set<Long> idsPendientes(String correo) {
        return Set.copyOf(solicitudes.idsPorUsuarioYEstado(correo, EstadoSolicitudDestacado.PENDIENTE));
    }

    @Transactional
    public void solicitar(Long publicacionId, String correo, int dias, String referencia, MultipartFile comprobante) {
        Publicacion publicacion = publicacionPropiaActiva(publicacionId, correo);
        exigirNoDestacada(publicacion);
        Plan plan = PLANES.stream().filter(p -> p.dias() == dias).findFirst()
                .orElseThrow(() -> new MonetizacionException("Selecciona uno de los planes disponibles."));
        if (solicitudes.existsByPublicacion_IdAndEstado(publicacionId, EstadoSolicitudDestacado.PENDIENTE)) {
            throw new MonetizacionException("Esta publicación ya tiene una solicitud en revisión.");
        }
        String prefijo = "UV-PUB-" + publicacionId + "-";
        if (referencia == null || !referencia.startsWith(prefijo)
                || !CODIGO.matcher(referencia.substring(prefijo.length())).matches()) {
            throw new MonetizacionException("La referencia no es válida. Recarga el formulario e inténtalo de nuevo.");
        }
        if (solicitudes.existsByReferencia(referencia)) {
            throw new MonetizacionException("La referencia ya fue utilizada. Recarga el formulario para generar otra.");
        }
        if (comprobante == null || comprobante.isEmpty()) {
            throw new MonetizacionException("Sube la imagen del comprobante de transferencia.");
        }

        String url;
        try {
            url = almacen.guardar(comprobante);
        } catch (PublicacionException ex) {
            throw new MonetizacionException(ex.getMessage());
        }
        try {
            SolicitudDestacado solicitud = new SolicitudDestacado();
            solicitud.setPublicacion(publicacion);
            solicitud.setUsuario(publicacion.getUsuario());
            solicitud.setDias(plan.dias());
            solicitud.setMonto(plan.monto());
            solicitud.setReferencia(referencia);
            solicitud.setComprobanteUrl(url);
            solicitudes.saveAndFlush(solicitud);
        } catch (DataIntegrityViolationException ex) {
            almacen.borrar(url);
            throw new MonetizacionException("Ya existe una solicitud pendiente o la referencia ya fue utilizada.");
        } catch (RuntimeException ex) {
            almacen.borrar(url);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<SolicitudDestacado> solicitudes() {
        List<SolicitudDestacado> pendientes =
                solicitudes.findAllByEstadoOrderByFechaSolicitudAsc(EstadoSolicitudDestacado.PENDIENTE);
        List<SolicitudDestacado> restantes = solicitudes.findAllByOrderByFechaSolicitudDesc().stream()
                .filter(s -> s.getEstado() != EstadoSolicitudDestacado.PENDIENTE).toList();
        return java.util.stream.Stream.concat(pendientes.stream(), restantes.stream()).toList();
    }

    @Transactional
    public void aprobar(Long id) {
        SolicitudDestacado solicitud = pendiente(id);
        Instant ahora = Instant.now();
        Instant inicio = solicitud.getPublicacion().getDestacadaHasta();
        if (inicio == null || inicio.isBefore(ahora)) inicio = ahora;
        solicitud.getPublicacion().setDestacadaHasta(inicio.plusSeconds(solicitud.getDias() * 86_400L));
        solicitud.setEstado(EstadoSolicitudDestacado.APROBADA);
        solicitud.setFechaResolucion(ahora);
        solicitudes.save(solicitud);
    }

    @Transactional
    public void rechazar(Long id, String motivo) {
        SolicitudDestacado solicitud = pendiente(id);
        String limpio = motivo == null || motivo.isBlank() ? null : motivo.trim();
        if (limpio != null && limpio.length() > 500) {
            throw new MonetizacionException("El motivo no puede superar 500 caracteres.");
        }
        solicitud.setEstado(EstadoSolicitudDestacado.RECHAZADA);
        solicitud.setMotivoRechazo(limpio);
        solicitud.setFechaResolucion(Instant.now());
        solicitudes.save(solicitud);
    }

    private SolicitudDestacado pendiente(Long id) {
        SolicitudDestacado solicitud = solicitudes.findByIdForUpdate(id)
                .orElseThrow(() -> new MonetizacionException("No encontramos esa solicitud."));
        if (solicitud.getEstado() != EstadoSolicitudDestacado.PENDIENTE) {
            throw new MonetizacionException("La solicitud ya fue resuelta.");
        }
        return solicitud;
    }

    private Publicacion publicacionPropiaActiva(Long id, String correo) {
        return publicaciones.findById(id)
                .filter(p -> p.getEstado() == EstadoPublicacion.ACTIVA && !p.isOcultaPorModeracion())
                .filter(p -> p.getUsuario().getCorreoInstitucional().equalsIgnoreCase(correo))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static void exigirNoDestacada(Publicacion publicacion) {
        if (publicacion.getDestacadaHasta() != null && publicacion.getDestacadaHasta().isAfter(Instant.now())) {
            throw new MonetizacionException("Esta publicación ya está destacada hasta "
                    + publicacion.getDestacadaHasta() + ".");
        }
    }
}
