package mx.uv.fiee.uventa.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.CupoPublicaciones;
import mx.uv.fiee.uventa.dto.ActividadRetribucionForm;
import mx.uv.fiee.uventa.dto.SolicitudRetribucionVista;
import mx.uv.fiee.uventa.model.ActividadRetribucion;
import mx.uv.fiee.uventa.model.EstadoSolicitudRetribucion;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.SolicitudRetribucion;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.ActividadRetribucionRepository;
import mx.uv.fiee.uventa.repository.SolicitudRetribucionRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class RetribucionService {
    private static final List<EstadoSolicitudRetribucion> SOLICITUDES_VISIBLES =
            List.of(EstadoSolicitudRetribucion.PENDIENTE, EstadoSolicitudRetribucion.EN_REVISION,
                    EstadoSolicitudRetribucion.RECHAZADA);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final ActividadRetribucionRepository actividades;
    private final SolicitudRetribucionRepository solicitudes;
    private final AlmacenImagenes almacen;

    @Transactional(readOnly = true)
    public CupoPublicaciones cupo(String correo) {
        Usuario usuario = usuario(correo);
        boolean ilimitado = usuario.getRol() == Rol.ADMIN;
        return CupoPublicaciones.builder()
                .consumidas(usuario.getPublicacionesConsumidas())
                .total(usuario.getCupoPublicaciones())
                .disponibles(ilimitado ? Integer.MAX_VALUE
                        : Math.max(0, usuario.getCupoPublicaciones() - usuario.getPublicacionesConsumidas()))
                .ilimitado(ilimitado)
                .colaboradorFiee(usuario.isColaboradorFiee())
                .build();
    }

    @Transactional(readOnly = true)
    public List<ActividadRetribucion> actividades() {
        return actividades.findByActivaTrueOrderByEjeAscTituloAsc();
    }

    @Transactional(readOnly = true)
    public List<ActividadRetribucion> todasLasActividades() {
        return actividades.findAllByOrderByEjeAscTituloAsc();
    }

    @Transactional(readOnly = true)
    public ActividadRetribucionForm formularioActividad(Long id) {
        ActividadRetribucion actividad = actividades.findById(id)
                .orElseThrow(() -> new RetribucionException("No encontramos esa actividad."));
        return ActividadRetribucionForm.de(actividad);
    }

    @Transactional
    public void guardarActividad(ActividadRetribucionForm form) {
        ActividadRetribucion actividad = form.getId() == null ? new ActividadRetribucion()
                : actividades.findById(form.getId())
                        .orElseThrow(() -> new RetribucionException("No encontramos esa actividad."));
        actividad.setEje(form.getEje().trim());
        actividad.setTitulo(form.getTitulo().trim());
        actividad.setDescripcion(form.getDescripcion().trim());
        actividad.setAreaResponsable(form.getAreaResponsable().trim());
        actividad.setInstrucciones(form.getInstrucciones().trim());
        actividad.setPublicacionesOtorgadas(form.getPublicacionesOtorgadas());
        if (form.getId() == null) actividad.setActiva(true);
        actividades.save(actividad);
    }

    @Transactional
    public void cambiarActividadActiva(Long id, boolean activa) {
        ActividadRetribucion actividad = actividades.findById(id)
                .orElseThrow(() -> new RetribucionException("No encontramos esa actividad."));
        actividad.setActiva(activa);
        actividades.save(actividad);
    }

    @Transactional(readOnly = true)
    public Optional<SolicitudRetribucionVista> solicitudActual(String correo) {
        Usuario usuario = usuario(correo);
        return solicitudes.findFirstByUsuarioIdAndEstadoInOrderByFechaCreacionDesc(
                        usuario.getId(), SOLICITUDES_VISIBLES)
                .map(RetribucionService::vista);
    }

    @Transactional
    public String solicitar(String correo, Long actividadId) {
        Usuario usuario = usuarios.findByCorreoInstitucionalIgnoreCaseForUpdate(correo)
                .orElseThrow(() -> new RetribucionException("No encontramos tu cuenta institucional."));
        if (usuario.getRol() == Rol.ADMIN) {
            throw new RetribucionException("Las cuentas administradoras no necesitan desbloquear publicaciones.");
        }
        if (usuario.getPublicacionesConsumidas() < usuario.getCupoPublicaciones()) {
            throw new RetribucionException("Aún tienes publicaciones disponibles en tu bloque gratuito.");
        }
        boolean yaSolicito = solicitudes.findFirstByUsuarioIdAndEstadoInOrderByFechaCreacionDesc(
                usuario.getId(), List.of(EstadoSolicitudRetribucion.PENDIENTE,
                        EstadoSolicitudRetribucion.EN_REVISION)).isPresent();
        if (yaSolicito) {
            throw new RetribucionException("Ya tienes una solicitud activa. Puedes consultar su estado aquí.");
        }
        ActividadRetribucion actividad = actividades.findById(actividadId)
                .filter(ActividadRetribucion::isActiva)
                .orElseThrow(() -> new RetribucionException("Selecciona una actividad disponible."));
        SolicitudRetribucion solicitud = new SolicitudRetribucion();
        solicitud.setUsuario(usuario);
        solicitud.setActividad(actividad);
        solicitud.setFolio(nuevoFolio());
        solicitud.setEstado(EstadoSolicitudRetribucion.PENDIENTE);
        solicitudes.save(solicitud);
        return solicitud.getFolio();
    }

    @Transactional
    public void subirEvidencia(Long solicitudId, String correo, MultipartFile archivo, String nota) {
        SolicitudRetribucion solicitud = solicitudes.findByIdForUpdate(solicitudId)
                .orElseThrow(() -> new RetribucionException("No encontramos esa solicitud."));
        if (!solicitud.getUsuario().getCorreoInstitucional().equalsIgnoreCase(correo)) {
            throw new RetribucionException("Esa solicitud no pertenece a tu cuenta.");
        }
        if (solicitud.getEstado() != EstadoSolicitudRetribucion.PENDIENTE
                && solicitud.getEstado() != EstadoSolicitudRetribucion.RECHAZADA) {
            throw new RetribucionException("La evidencia de esta solicitud ya está en revisión o fue aprobada.");
        }
        if (archivo == null || archivo.isEmpty()) {
            throw new RetribucionException("Selecciona una imagen de evidencia.");
        }
        if (nota != null && nota.trim().length() > 400) {
            throw new RetribucionException("La nota no puede superar 400 caracteres.");
        }
        String anterior = solicitud.getEvidenciaUrl();
        String evidencia;
        try {
            evidencia = almacen.guardar(archivo);
        } catch (PublicacionException ex) {
            throw new RetribucionException(ex.getMessage());
        }
        solicitud.setEvidenciaUrl(evidencia);
        solicitud.setNotaUsuario(limpiar(nota));
        solicitud.setComentarioAdmin(null);
        solicitud.setAdmin(null);
        solicitud.setFechaResolucion(null);
        solicitud.setEstado(EstadoSolicitudRetribucion.EN_REVISION);
        try {
            solicitudes.saveAndFlush(solicitud);
        } catch (RuntimeException ex) {
            almacen.borrar(evidencia);
            throw ex;
        }
        if (anterior != null) almacen.borrar(anterior);
    }

    @Transactional(readOnly = true)
    public List<SolicitudRetribucionVista> pendientesRevision() {
        return solicitudes.findByEstadoOrderByFechaCreacionAsc(EstadoSolicitudRetribucion.EN_REVISION)
                .stream().map(RetribucionService::vista).toList();
    }

    @Transactional(readOnly = true)
    public long pendientesRevisionCount() {
        return solicitudes.countByEstado(EstadoSolicitudRetribucion.EN_REVISION);
    }

    @Transactional
    public void aprobar(Long solicitudId, String correoAdmin) {
        SolicitudRetribucion solicitudInicial = solicitudes.findById(solicitudId)
                .orElseThrow(() -> new RetribucionException("No encontramos esa solicitud."));
        Usuario usuario = usuarios.findByIdForUpdate(solicitudInicial.getUsuario().getId())
                .orElseThrow(() -> new RetribucionException("No encontramos la cuenta de la solicitud."));
        SolicitudRetribucion solicitud = solicitudes.findByIdForUpdate(solicitudId)
                .orElseThrow(() -> new RetribucionException("No encontramos esa solicitud."));
        exigirRevision(solicitud);
        Usuario admin = usuario(correoAdmin);

        int nuevoCupo;
        try {
            nuevoCupo = Math.addExact(usuario.getCupoPublicaciones(),
                    solicitud.getActividad().getPublicacionesOtorgadas());
            usuario.setRetribucionesCompletadas(Math.addExact(usuario.getRetribucionesCompletadas(), 1));
        } catch (ArithmeticException ex) {
            throw new RetribucionException("No se pudo actualizar el cupo por un límite numérico.");
        }
        usuario.setCupoPublicaciones(nuevoCupo);
        usuario.setColaboradorFiee(true);
        solicitud.setEstado(EstadoSolicitudRetribucion.APROBADA);
        resolver(solicitud, admin);
    }

    @Transactional
    public void rechazar(Long solicitudId, String correoAdmin, String comentario) {
        String texto = limpiar(comentario);
        if (texto == null) throw new RetribucionException("Escribe un comentario para explicar el rechazo.");
        if (texto.length() > 300) throw new RetribucionException("El comentario no puede superar 300 caracteres.");
        SolicitudRetribucion solicitud = solicitudes.findByIdForUpdate(solicitudId)
                .orElseThrow(() -> new RetribucionException("No encontramos esa solicitud."));
        exigirRevision(solicitud);
        solicitud.setEstado(EstadoSolicitudRetribucion.RECHAZADA);
        solicitud.setComentarioAdmin(texto);
        resolver(solicitud, usuario(correoAdmin));
    }

    private void resolver(SolicitudRetribucion solicitud, Usuario admin) {
        solicitud.setAdmin(admin);
        solicitud.setFechaResolucion(Instant.now());
    }

    private static void exigirRevision(SolicitudRetribucion solicitud) {
        if (solicitud.getEstado() != EstadoSolicitudRetribucion.EN_REVISION) {
            throw new RetribucionException("Esta solicitud ya fue atendida o aún no tiene evidencia.");
        }
    }

    private Usuario usuario(String correo) {
        return usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .orElseThrow(() -> new RetribucionException("No encontramos tu cuenta institucional."));
    }

    private String nuevoFolio() {
        String folio;
        do {
            folio = "FIEE-" + Year.now().getValue() + "-" + String.format("%04d", RANDOM.nextInt(10_000));
        } while (solicitudes.existsByFolio(folio));
        return folio;
    }

    private static SolicitudRetribucionVista vista(SolicitudRetribucion solicitud) {
        ActividadRetribucion actividad = solicitud.getActividad();
        Usuario usuario = solicitud.getUsuario();
        return SolicitudRetribucionVista.builder()
                .id(solicitud.getId())
                .folio(solicitud.getFolio())
                .estado(solicitud.getEstado())
                .evidenciaUrl(solicitud.getEvidenciaUrl())
                .notaUsuario(solicitud.getNotaUsuario())
                .comentarioAdmin(solicitud.getComentarioAdmin())
                .fechaCreacion(solicitud.getFechaCreacion())
                .actividad(actividad.getTitulo())
                .eje(actividad.getEje())
                .descripcionActividad(actividad.getDescripcion())
                .areaResponsable(actividad.getAreaResponsable())
                .instrucciones(actividad.getInstrucciones())
                .publicacionesOtorgadas(actividad.getPublicacionesOtorgadas())
                .usuario(usuario.getNombre() + " " + usuario.getApellidos())
                .correoUsuario(usuario.getCorreoInstitucional())
                .build();
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
