package mx.uv.fiee.uventa.config;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.uv.fiee.uventa.model.*;
import mx.uv.fiee.uventa.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga publicaciones y reportes de ejemplo para una presentación.
 * Solo corre con el perfil "demo" y una sola vez por base de datos.
 * Los vendedores de ejemplo están inactivos: nadie puede iniciar sesión con ellos.
 */
@Component
@Profile("demo")
@Slf4j
@RequiredArgsConstructor
public class DemoDataLoader implements ApplicationRunner {

    private static final String DEMO_ANA_CORREO = "demo.ana@estudiantes.uv.mx";
    private static final List<String> DEMO_CORREOS = List.of(
            DEMO_ANA_CORREO,
            "demo.diego@estudiantes.uv.mx",
            "demo.sofia@estudiantes.uv.mx",
            "demo.ivan@estudiantes.uv.mx");
    private static final Map<String, String> IMAGENES_DEMO = Map.ofEntries(
            Map.entry("Circuitos eléctricos, Dorf (10.ª ed.)", "circuito-dorf.jpg"),
            Map.entry("Kit de resistencias y protoboard", "kit-resistencias-protoboard.jpg"),
            Map.entry("Arduino UNO con cables y sensores", "arduino-uno-sensores.jpg"),
            Map.entry("Calculadora científica Casio fx-991", "calculadora-casio-fx991.jpg"),
            Map.entry("Bata de laboratorio, talla M", "bata-laboratorio-m.jpg"),
            Map.entry("Pastel de zanahoria por rebanada", "pastel-zanahoria-rebanada.jpg"),
            Map.entry("Apuntes de Estructura de datos", "apuntes-estructura-datos.jpg"),
            Map.entry("Asesoría de programación en Python", "asesoria-python.jpg"),
            Map.entry("Fresas con crema (vaso grande)", "fresas-con-crema.jpg"),
            Map.entry("Lámpara de escritorio LED", "lampara-escritorio-led.jpg"),
            Map.entry("Multímetro digital", "multimetro-digital.jpg"),
            Map.entry("Mochila para laptop de 15 pulgadas", "mochila-laptop-15.jpg"),
            Map.entry("Sistemas digitales, Tocci", "sistemas-digitales-tocci.jpg"),
            Map.entry("Tutorías de Cálculo integral", "tutorias-calculo-integral.jpg"),
            Map.entry("Teclado mecánico compacto", "teclado-mecanico-compacto.jpg"),
            Map.entry("Brownies caseros (caja de 6)", "brownies-caja-6.jpg"));

    private final UsuarioRepository usuarios;
    private final CarreraRepository carreras;
    private final CategoriaRepository categorias;
    private final PublicacionRepository publicaciones;
    private final ReporteRepository reportes;
    private final PasswordEncoder encoder;

    @PersistenceContext
    private EntityManager em;

    private int contador = 0;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.findByCorreoInstitucionalIgnoreCase(DEMO_ANA_CORREO).isPresent()) {
            asociarImagenesDemoExistentes();
            log.info("[DEMO] Ya existen los datos de ejemplo; no se vuelven a cargar.");
            return;
        }
        List<Carrera> cs = carreras.findByActivaTrueOrderByNombreAsc();
        if (cs.isEmpty()) {
            log.warn("[DEMO] No hay carreras en la base; se omiten los datos de ejemplo.");
            return;
        }
        Usuario ana = vendedor("Ana", "López Cruz", "demo.ana", "S00000001", cs.get(0));
        Usuario diego = vendedor("Diego", "Ramírez Soto", "demo.diego", "S00000002", cs.get(cs.size() > 1 ? 1 : 0));
        Usuario sofia = vendedor("Sofía", "García Mora", "demo.sofia", "S00000003", cs.get(cs.size() > 2 ? 2 : 0));
        Usuario ivan = vendedor("Iván", "Pérez Luna", "demo.ivan", "S00000004", cs.get(0));

        final String LIB = "Libros y material académico", ELE = "Electrónica y tecnología",
                ROP = "Ropa y accesorios", ALI = "Alimentos", SER = "Servicios estudiantiles",
                HOG = "Hogar y artículos generales";

        item(ana, LIB, TipoOferta.VENTA, "Circuitos eléctricos, Dorf (10.ª ed.)",
                "Buen estado. Algunos capítulos subrayados a lápiz.", 220, Condicion.USADO, "Circuitos eléctricos", 3, 1, true);
        item(diego, ELE, TipoOferta.DONACION, "Kit de resistencias y protoboard",
                "Resistencias de varios valores y una protoboard de 830 puntos. Lo regalo a quien lo necesite.", 0, Condicion.COMO_NUEVO, "Electrónica analógica", 2, 2, false);
        Publicacion arduino = item(sofia, ELE, TipoOferta.VENTA, "Arduino UNO con cables y sensores",
                "Incluye cable USB, jumpers y 3 sensores. Funciona perfecto.", 350, Condicion.USADO, "Microcontroladores", 5, 3, true);
        Publicacion calculadora = item(ana, LIB, TipoOferta.VENTA, "Calculadora científica Casio fx-991",
                "Casi sin uso. Incluye tapa.", 180, Condicion.COMO_NUEVO, "Cálculo diferencial", 1, 4, false);
        item(ivan, ROP, TipoOferta.INTERCAMBIO, "Bata de laboratorio, talla M",
                "La cambio por una talla L.", 0, Condicion.USADO, "Laboratorio de física", 2, 5, false);
        item(diego, ALI, TipoOferta.VENTA, "Pastel de zanahoria por rebanada",
                "Hecho el mismo día. Entrega en cafetería entre clases.", 25, Condicion.NUEVO, null, null, 0, true);
        item(sofia, LIB, TipoOferta.VENTA, "Apuntes de Estructura de datos",
                "Apuntes completos del semestre, a computadora.", 40, Condicion.USADO, "Estructura de datos", 3, 6, false);
        item(ivan, SER, TipoOferta.VENTA, "Asesoría de programación en Python",
                "Sesiones de 1 hora para principiantes.", 80, Condicion.NUEVO, "Programación", 1, 2, false);
        item(ana, ALI, TipoOferta.VENTA, "Fresas con crema (vaso grande)",
                "Preparadas al momento.", 35, Condicion.NUEVO, null, null, 1, false);
        item(diego, HOG, TipoOferta.VENTA, "Lámpara de escritorio LED",
                "Luz cálida y fría, con brazo flexible.", 90, Condicion.COMO_NUEVO, null, null, 7, false);
        item(sofia, ELE, TipoOferta.VENTA, "Multímetro digital",
                "Mide voltaje, corriente y resistencia. Con puntas nuevas.", 150, Condicion.USADO, "Instrumentación", 4, 8, false);
        item(ivan, ROP, TipoOferta.VENTA, "Mochila para laptop de 15 pulgadas",
                "Con compartimento acolchado y puerto USB.", 200, Condicion.USADO, null, null, 9, false);
        item(ana, LIB, TipoOferta.DONACION, "Sistemas digitales, Tocci",
                "Lo dono a quien lo vaya a usar este semestre.", 0, Condicion.USADO, "Sistemas digitales", 4, 10, false);
        item(diego, SER, TipoOferta.VENTA, "Tutorías de Cálculo integral",
                "Resolución de ejercicios y preparación de exámenes.", 100, Condicion.NUEVO, "Cálculo integral", 2, 3, false);
        item(sofia, ELE, TipoOferta.INTERCAMBIO, "Teclado mecánico compacto",
                "Lo cambio por un mouse inalámbrico.", 0, Condicion.USADO, null, null, 4, false);
        item(ivan, ALI, TipoOferta.VENTA, "Brownies caseros (caja de 6)",
                "Con nuez. Pedidos con un día de anticipación.", 60, Condicion.NUEVO, null, null, 0, false);

        reporte(ana, arduino, "Posible fraude o estafa",
                "Reporte de demostración para mostrar la revisión de una publicación.");
        reporte(diego, calculadora, "Producto distinto al publicado",
                "Reporte de demostración para mostrar la resolución de un reporte.");

        log.info("[DEMO] Se cargaron {} publicaciones de ejemplo.", contador);
    }

    private Usuario vendedor(String nombre, String apellidos, String alias, String matricula, Carrera carrera) {
        String correo = alias + "@estudiantes.uv.mx";
        return usuarios.findByCorreoInstitucionalIgnoreCase(correo).orElseGet(() -> {
            Usuario u = new Usuario();
            u.setNombre(nombre);
            u.setApellidos(apellidos);
            u.setCorreoInstitucional(correo);
            u.setCorreoVerificado(true);
            u.setPasswordHash(encoder.encode(UUID.randomUUID().toString()));
            u.setTipoUsuario(TipoUsuario.ESTUDIANTE);
            u.setMatricula(matricula);
            u.setCarrera(carrera);
            u.setActivo(false); // cuenta de ejemplo: no puede iniciar sesión
            return usuarios.save(u);
        });
    }

    private Publicacion item(Usuario vendedor, String categoria, TipoOferta tipo, String titulo, String descripcion,
                             int precio, Condicion condicion, String materia, Integer semestre, int diasAtras,
                             boolean destacada) {
        Categoria cat = categorias.findAll().stream()
                .filter(c -> c.getNombre().equals(categoria)).findFirst().orElse(null);
        if (cat == null) {
            log.warn("[DEMO] No existe la categoría '{}'; se omite '{}'.", categoria, titulo);
            return null;
        }
        Publicacion p = new Publicacion();
        p.setUsuario(vendedor);
        p.setCategoria(cat);
        p.setTipo(tipo);
        p.setTitulo(titulo);
        p.setDescripcion(descripcion);
        p.setPrecio(BigDecimal.valueOf(precio));
        p.setCondicion(condicion);
        p.setMateria(materia);
        p.setSemestre(semestre == null ? null : semestre.shortValue());
        p.setPuntoEntrega(tipo == TipoOferta.VENTA && categoria.equals("Alimentos")
                ? "Cafetería" : "Biblioteca");
        Instant fecha = Instant.now().minus(Duration.ofDays(diasAtras)).minus(Duration.ofMinutes(7L * contador));
        p.setFechaPublicacion(fecha);
        p.setFechaActualizacion(fecha);
        agregarImagenDemo(p);
        publicaciones.save(p);
        contador++;

        if (destacada) {
            em.createNativeQuery("INSERT INTO destacado (id_publicacion, id_plan, fecha_inicio, fecha_fin, estado) "
                    + "SELECT CAST(?1 AS bigint), id_plan, now(), now() + interval '7 days', 'ACTIVO' "
                    + "FROM plan_destacado ORDER BY id_plan LIMIT 1")
                .setParameter(1, p.getId())
                .executeUpdate();
        }
        return p;
    }

    private void asociarImagenesDemoExistentes() {
        for (String correo : DEMO_CORREOS) {
            usuarios.findByCorreoInstitucionalIgnoreCase(correo).ifPresent(vendedor ->
                    publicaciones.findByUsuarioIdAndEstadoNotOrderByFechaPublicacionDesc(
                                    vendedor.getId(), EstadoPublicacion.ELIMINADA)
                            .forEach(this::agregarImagenDemo));
        }
    }

    private void agregarImagenDemo(Publicacion publicacion) {
        String archivo = IMAGENES_DEMO.get(publicacion.getTitulo());
        if (archivo == null || !publicacion.getImagenes().isEmpty()) return;

        String recurso = "static/img/demo/" + archivo;
        if (!new ClassPathResource(recurso).exists()) {
            log.warn("[DEMO] Falta la imagen src/main/resources/{}.", recurso);
            return;
        }

        ImagenPublicacion imagen = new ImagenPublicacion();
        imagen.setPublicacion(publicacion);
        imagen.setUrl("/img/demo/" + archivo);
        imagen.setOrden((short) 1);
        publicacion.getImagenes().add(imagen);
    }

    private void reporte(Usuario reportante, Publicacion publicacion, String motivo, String descripcion) {
        if (publicacion == null) return;
        Reporte reporte = new Reporte();
        reporte.setReportante(reportante);
        reporte.setPublicacion(publicacion);
        reporte.setMotivo(motivo);
        reporte.setDescripcion(descripcion);
        reportes.save(reporte);
    }
}
