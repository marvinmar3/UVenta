package mx.uv.fiee.uventa.service;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.AdminVistas;
import mx.uv.fiee.uventa.dto.CategoriaForm;
import mx.uv.fiee.uventa.model.Categoria;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.Reporte;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CategoriaRepository;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.ReporteRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.util.Formato;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Moderación y administración de UVenta: reportes, publicaciones, usuarios, categorías y estadísticas.
 * Todas las acciones reciben el correo del administrador que las ejecuta para dejar constancia.
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    public static final String ABIERTO = "ABIERTO";
    public static final String REVISADO = "REVISADO";   // descartado: no se tomó ninguna acción
    public static final String RESUELTO = "RESUELTO";   // se ocultó o eliminó la publicación
    public static final List<String> ESTADOS_REPORTE = List.of(ABIERTO, RESUELTO, REVISADO);
    /** Máximo de filas por listado (el panel es para una facultad, no necesita paginación compleja). */
    public static final int LIMITE = 100;

    private static final List<EstadoPublicacion> VIGENTES = List.of(EstadoPublicacion.ACTIVA, EstadoPublicacion.RESERVADA);
    private static final DateTimeFormatter MES_ANIO =
            DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("es-MX")).withZone(ZoneId.of("America/Mexico_City"));

    private final ReporteRepository reportes;
    private final PublicacionRepository publicaciones;
    private final UsuarioRepository usuarios;
    private final CategoriaRepository categorias;

    // ------------------------------------------------------------ estadísticas

    @Transactional(readOnly = true)
    public AdminVistas.Estadisticas estadisticas() {
        Instant hace30 = Instant.now().minus(Duration.ofDays(30));

        Map<EstadoPublicacion, Long> porEstado = new EnumMap<>(EstadoPublicacion.class);
        for (Object[] fila : publicaciones.conteoPorEstado()) {
            porEstado.put((EstadoPublicacion) fila[0], (Long) fila[1]);
        }
        long maxEstado = porEstado.values().stream().mapToLong(Long::longValue).max().orElse(0);
        List<AdminVistas.Conteo> estados = new ArrayList<>();
        for (EstadoPublicacion e : EstadoPublicacion.values()) {
            long n = porEstado.getOrDefault(e, 0L);
            estados.add(new AdminVistas.Conteo(e.getEtiqueta(), n, porcentaje(n, maxEstado), e.getClase()));
        }

        List<Object[]> filasCat = publicaciones.conteoPorCategoria(VIGENTES);
        long maxCat = filasCat.stream().mapToLong(f -> (Long) f[1]).max().orElse(0);
        List<AdminVistas.Conteo> cats = filasCat.stream()
                .map(f -> new AdminVistas.Conteo((String) f[0], (Long) f[1], porcentaje((Long) f[1], maxCat), null))
                .toList();

        long totalPublicaciones = porEstado.entrySet().stream()
                .filter(e -> e.getKey() != EstadoPublicacion.ELIMINADA)
                .mapToLong(Map.Entry::getValue).sum();

        return AdminVistas.Estadisticas.builder()
                .usuarios(usuarios.count())
                .usuariosActivos(usuarios.countByActivoTrue())
                .usuariosNuevos30(usuarios.countByFechaRegistroAfter(hace30))
                .administradores(usuarios.countByRolAndActivoTrue(Rol.ADMIN))
                .publicaciones(totalPublicaciones)
                .publicacionesNuevas30(publicaciones.countByFechaPublicacionAfter(hace30))
                .publicacionesOcultas(publicaciones.countByOcultaPorModeracionTrue())
                .reportesAbiertos(reportes.countByEstado(ABIERTO))
                .porEstado(estados)
                .porCategoria(cats)
                .reportesRecientes(reportes.conDetalle(ABIERTO).stream().limit(5).map(this::vista).toList())
                .build();
    }

    @Transactional(readOnly = true)
    public long reportesAbiertos() {
        return reportes.countByEstado(ABIERTO);
    }

    @Transactional(readOnly = true)
    public Map<String, Long> conteoReportes() {
        Map<String, Long> m = new HashMap<>();
        ESTADOS_REPORTE.forEach(e -> m.put(e, reportes.countByEstado(e)));
        return m;
    }

    // ---------------------------------------------------------------- reportes

    @Transactional(readOnly = true)
    public List<AdminVistas.Reporte> reportes(String estado) {
        String e = ESTADOS_REPORTE.contains(estado) ? estado : ABIERTO;
        return reportes.conDetalle(e).stream().limit(LIMITE).map(this::vista).toList();
    }

    /** El reporte no procede: se marca como revisado y la publicación sigue igual. */
    @Transactional
    public String descartarReporte(Long id, String correoAdmin, String nota) {
        Reporte r = reportes.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!ABIERTO.equals(r.getEstado())) throw new AdminException("Ese reporte ya fue atendido.");
        r.setEstado(REVISADO);
        r.setAdmin(admin(correoAdmin));
        r.setResolucion(recortar(vacio(nota) ? "Sin acción: el reporte no procede." : nota.trim()));
        r.setFechaResolucion(Instant.now());
        return "Reporte descartado. La publicación sigue igual.";
    }

    /** Oculta la publicación reportada y cierra todos sus reportes abiertos como resueltos. */
    @Transactional
    public String ocultarPorReporte(Long id, String correoAdmin, String motivo) {
        Reporte r = reportes.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!ABIERTO.equals(r.getEstado())) throw new AdminException("Ese reporte ya fue atendido.");
        String m = vacio(motivo) ? r.getMotivo() : motivo.trim();
        return ocultarPublicacion(r.getPublicacion().getId(), correoAdmin, m);
    }

    // ----------------------------------------------------------- publicaciones

    @Transactional(readOnly = true)
    public List<AdminVistas.Publicacion> publicaciones(String q, String filtro) {
        Specification<Publicacion> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.notEqual(root.get("estado"), EstadoPublicacion.ELIMINADA));
            if (!vacio(q)) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                ps.add(cb.or(cb.like(cb.lower(root.<String>get("titulo")), like),
                        cb.like(cb.lower(root.get("usuario").<String>get("correoInstitucional")), like)));
            }
            if ("ocultas".equals(filtro)) {
                ps.add(cb.isTrue(root.<Boolean>get("ocultaPorModeracion")));
            } else if ("reportadas".equals(filtro)) {
                Subquery<Long> sub = query.subquery(Long.class);
                var r = sub.from(Reporte.class);
                sub.select(r.<Long>get("id")).where(cb.equal(r.get("publicacion"), root), cb.equal(r.get("estado"), ABIERTO));
                ps.add(cb.exists(sub));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
        Map<Long, Long> abiertos = new HashMap<>();
        for (Object[] f : reportes.abiertosPorPublicacion()) abiertos.put((Long) f[0], (Long) f[1]);

        return publicaciones.findAll(spec, PageRequest.of(0, LIMITE, Sort.by(Sort.Direction.DESC, "fechaPublicacion")))
                .stream().map(p -> AdminVistas.Publicacion.builder()
                        .id(p.getId())
                        .titulo(p.getTitulo())
                        .categoria(p.getCategoria().getNombre())
                        .vendedor(Formato.nombreCorto(p.getUsuario().getNombre(), p.getUsuario().getApellidos()))
                        .vendedorCorreo(p.getUsuario().getCorreoInstitucional())
                        .estado(p.getEstado().getEtiqueta())
                        .clase(p.getEstado().getClase())
                        .oculta(p.isOcultaPorModeracion())
                        .motivoModeracion(p.getMotivoModeracion())
                        .reportesAbiertos(abiertos.getOrDefault(p.getId(), 0L))
                        .hace(Formato.hace(p.getFechaPublicacion()))
                        .precioTexto(Formato.precioTexto(p.getTipo(), p.getPrecio()))
                        .build())
                .toList();
    }

    /** La saca del catálogo; el dueño la ve como "Oculta por moderación" y ya no puede reactivarla. */
    @Transactional
    public String ocultarPublicacion(Long id, String correoAdmin, String motivo) {
        Publicacion p = publicacion(id);
        if (p.getEstado() == EstadoPublicacion.ELIMINADA) throw new AdminException("La publicación ya estaba eliminada.");
        Usuario admin = admin(correoAdmin);
        String m = recortar(vacio(motivo) ? "Incumple las reglas de la comunidad." : motivo.trim());
        p.setOcultaPorModeracion(true);
        p.setMotivoModeracion(m);
        if (p.getEstado() != EstadoPublicacion.FINALIZADA) p.setEstado(EstadoPublicacion.PAUSADA);
        p.setFechaActualizacion(Instant.now());
        publicaciones.saveAndFlush(p);
        int cerrados = reportes.cerrarAbiertosDe(id, RESUELTO, admin, "Publicación ocultada: " + m, Instant.now());
        return cerrados > 0
                ? "Publicación ocultada y " + cerrados + (cerrados == 1 ? " reporte resuelto." : " reportes resueltos.")
                : "Publicación ocultada.";
    }

    /** Quita la marca de moderación; queda pausada para que su dueño decida si la vuelve a activar. */
    @Transactional
    public String restaurarPublicacion(Long id, String correoAdmin) {
        admin(correoAdmin);
        Publicacion p = publicacion(id);
        if (!p.isOcultaPorModeracion()) throw new AdminException("Esa publicación no estaba oculta.");
        p.setOcultaPorModeracion(false);
        p.setMotivoModeracion(null);
        p.setFechaActualizacion(Instant.now());
        return "Publicación restaurada. Su dueño ya puede activarla de nuevo.";
    }

    @Transactional
    public String eliminarPublicacion(Long id, String correoAdmin, String motivo) {
        Usuario admin = admin(correoAdmin);
        Publicacion p = publicacion(id);
        if (p.getEstado() == EstadoPublicacion.ELIMINADA) throw new AdminException("La publicación ya estaba eliminada.");
        String m = recortar(vacio(motivo) ? "Eliminada por moderación." : motivo.trim());
        p.setEstado(EstadoPublicacion.ELIMINADA);
        p.setOcultaPorModeracion(true);
        p.setMotivoModeracion(m);
        p.setFechaActualizacion(Instant.now());
        publicaciones.saveAndFlush(p);
        reportes.cerrarAbiertosDe(id, RESUELTO, admin, "Publicación eliminada: " + m, Instant.now());
        return "Publicación eliminada.";
    }

    // ---------------------------------------------------------------- usuarios

    @Transactional(readOnly = true)
    public List<AdminVistas.Usuario> usuarios(String q, String filtro, String correoAdmin) {
        Specification<Usuario> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (!vacio(q)) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                ps.add(cb.or(
                        cb.like(cb.lower(cb.concat(cb.concat(root.<String>get("nombre"), " "), root.<String>get("apellidos"))), like),
                        cb.like(cb.lower(root.<String>get("correoInstitucional")), like),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("matricula"), "")), like)));
            }
            switch (filtro == null ? "" : filtro) {
                case "activos" -> ps.add(cb.isTrue(root.<Boolean>get("activo")));
                case "inactivos" -> ps.add(cb.isFalse(root.<Boolean>get("activo")));
                case "admins" -> ps.add(cb.equal(root.get("rol"), Rol.ADMIN));
                case "sinverificar" -> ps.add(cb.isFalse(root.<Boolean>get("correoVerificado")));
                default -> { }
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
        return usuarios.findAll(spec, PageRequest.of(0, LIMITE, Sort.by(Sort.Direction.DESC, "fechaRegistro")))
                .stream().map(u -> AdminVistas.Usuario.builder()
                        .id(u.getId())
                        .nombre(u.getNombre() + " " + u.getApellidos())
                        .iniciales(Formato.iniciales(u.getNombre(), u.getApellidos()))
                        .correo(u.getCorreoInstitucional())
                        .tipo(tipoTexto(u))
                        .matricula(u.getMatricula())
                        .carrera(u.getCarrera() == null ? null : u.getCarrera().getNombre())
                        .activo(u.isActivo())
                        .verificado(u.isCorreoVerificado())
                        .admin(u.getRol() == Rol.ADMIN)
                        .yo(u.getCorreoInstitucional().equalsIgnoreCase(correoAdmin))
                        .publicacionesVigentes(publicaciones.countByUsuarioIdAndEstadoIn(u.getId(), VIGENTES))
                        .miembroDesde(u.getFechaRegistro() == null ? "" : MES_ANIO.format(u.getFechaRegistro()))
                        .build())
                .toList();
    }

    /** Reactiva una cuenta desactivada (por su dueño o por un administrador). Sus publicaciones siguen pausadas. */
    @Transactional
    public String activarUsuario(Long id, String correoAdmin) {
        Usuario u = otroUsuario(id, correoAdmin);
        if (u.isActivo()) throw new AdminException("Esa cuenta ya está activa.");
        u.setActivo(true);
        return u.isCorreoVerificado()
                ? "Cuenta reactivada. " + u.getNombre() + " ya puede iniciar sesión."
                : "Cuenta reactivada, pero su correo sigue sin verificar: deberá verificarlo para entrar.";
    }

    /** Bloquea el acceso y pausa sus publicaciones vigentes. */
    @Transactional
    public String desactivarUsuario(Long id, String correoAdmin) {
        Usuario u = otroUsuario(id, correoAdmin);
        if (!u.isActivo()) throw new AdminException("Esa cuenta ya estaba desactivada.");
        u.setActivo(false);
        usuarios.saveAndFlush(u);
        int pausadas = publicaciones.cambiarEstadoDeUsuario(u.getId(), VIGENTES, EstadoPublicacion.PAUSADA, Instant.now());
        return "Cuenta desactivada" + (pausadas > 0 ? " y " + pausadas + " publicación(es) pausada(s)." : ".");
    }

    @Transactional
    public String cambiarRol(Long id, String correoAdmin) {
        Usuario u = otroUsuario(id, correoAdmin);
        if (u.getRol() == Rol.ADMIN) {
            u.setRol(Rol.USUARIO);
            return u.getNombre() + " ya no es administrador.";
        }
        if (!u.isActivo()) throw new AdminException("Reactiva la cuenta antes de darle permisos de administrador.");
        u.setRol(Rol.ADMIN);
        return u.getNombre() + " ahora es administrador.";
    }

    // -------------------------------------------------------------- categorías

    @Transactional(readOnly = true)
    public List<AdminVistas.Categoria> categorias() {
        return categorias.findAllByOrderByNombreAsc().stream().map(c -> AdminVistas.Categoria.builder()
                        .id(c.getId())
                        .nombre(c.getNombre())
                        .descripcion(c.getDescripcion())
                        .icono(c.getIcono())
                        .activa(c.isActiva())
                        .publicaciones(publicaciones.countByCategoriaId(c.getId()))
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaForm formulario(Long id) {
        Categoria c = categorias.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        CategoriaForm f = new CategoriaForm();
        f.setId(c.getId());
        f.setNombre(c.getNombre());
        f.setDescripcion(c.getDescripcion());
        f.setIcono(c.getIcono());
        return f;
    }

    /** Crea o edita según traiga id. El nombre no puede repetirse (sin distinguir mayúsculas). */
    @Transactional
    public String guardarCategoria(CategoriaForm f) {
        String nombre = f.getNombre().trim().replaceAll("\\s+", " ");
        boolean repetido = f.getId() == null
                ? categorias.existsByNombreIgnoreCase(nombre)
                : categorias.existsByNombreIgnoreCaseAndIdNot(nombre, f.getId());
        if (repetido) throw new AdminException("Ya existe una categoría llamada «" + nombre + "».");

        Categoria c = f.getId() == null ? new Categoria()
                : categorias.findById(f.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        c.setNombre(nombre);
        c.setDescripcion(vacio(f.getDescripcion()) ? null : f.getDescripcion().trim());
        c.setIcono(f.getIcono().trim());
        categorias.save(c);
        return f.getId() == null ? "Categoría «" + nombre + "» creada." : "Categoría actualizada.";
    }

    /** No se borran categorías (hay publicaciones que las usan): solo se ocultan del formulario y del menú. */
    @Transactional
    public String cambiarCategoria(Long id, boolean activa) {
        Categoria c = categorias.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        c.setActiva(activa);
        return activa ? "Categoría «" + c.getNombre() + "» activada."
                : "Categoría «" + c.getNombre() + "» desactivada. Sus publicaciones siguen visibles.";
    }

    // ------------------------------------------------------------------ ayudas

    private AdminVistas.Reporte vista(Reporte r) {
        Publicacion p = r.getPublicacion();
        Usuario v = p.getUsuario();
        return AdminVistas.Reporte.builder()
                .id(r.getId())
                .motivo(r.getMotivo())
                .descripcion(r.getDescripcion())
                .estado(r.getEstado())
                .hace(Formato.hace(r.getFecha()))
                .reportante(r.getReportante().getCorreoInstitucional())
                .publicacionId(p.getId())
                .publicacionTitulo(p.getTitulo())
                .publicacionEstado(p.getEstado().getEtiqueta())
                .publicacionClase(p.getEstado().getClase())
                .publicacionOculta(p.isOcultaPorModeracion())
                .vendedor(Formato.nombreCorto(v.getNombre(), v.getApellidos()))
                .vendedorId(v.getId())
                .admin(r.getAdmin() == null ? null : r.getAdmin().getCorreoInstitucional())
                .resolucion(r.getResolucion())
                .resueltoHace(r.getFechaResolucion() == null ? null : Formato.hace(r.getFechaResolucion()))
                .build();
    }

    private Usuario admin(String correo) {
        Usuario u = usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (u.getRol() != Rol.ADMIN) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return u;
    }

    /** Un administrador no puede desactivarse ni quitarse el rol a sí mismo (evita quedarse sin acceso). */
    private Usuario otroUsuario(Long id, String correoAdmin) {
        Usuario yo = admin(correoAdmin);
        if (yo.getId().equals(id)) throw new AdminException("No puedes modificar tu propia cuenta desde el panel.");
        return usuarios.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Publicacion publicacion(Long id) {
        return publicaciones.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static String tipoTexto(Usuario u) {
        if (u.getTipoUsuario() == null) return "—";
        return switch (u.getTipoUsuario()) {
            case ESTUDIANTE -> "Estudiante";
            case EGRESADO -> "Egresado";
            case PERSONAL -> "Personal UV";
        };
    }

    private static int porcentaje(long n, long max) {
        return max == 0 ? 0 : (int) Math.max(n > 0 ? 4 : 0, Math.round(n * 100.0 / max));
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }

    private static String recortar(String s) {
        return s.length() <= 200 ? s : s.substring(0, 197) + "...";
    }
}
