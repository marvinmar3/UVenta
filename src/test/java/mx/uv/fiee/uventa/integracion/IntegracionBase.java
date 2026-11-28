package mx.uv.fiee.uventa.integracion;

import java.math.BigDecimal;
import java.util.UUID;
import mx.uv.fiee.uventa.model.Categoria;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.Reporte;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.TipoOferta;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CategoriaRepository;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.ReporteRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base de las pruebas de integración: contexto completo de Spring + PostgreSQL real (con Flyway).
 * Cada prueba es una transacción que se revierte al final, así que los datos creados aquí no quedan en la base.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
public abstract class IntegracionBase {

    public static final String PASSWORD = "Secreta123!";

    @Autowired protected UsuarioRepository usuarios;
    @Autowired protected PublicacionRepository publicaciones;
    @Autowired protected ReporteRepository reportes;
    @Autowired protected CategoriaRepository categorias;
    @Autowired protected PasswordEncoder encoder;

    /** Cuenta de personal UV (no exige matrícula ni carrera), verificada y activa. */
    protected Usuario usuario(String prefijo, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre("Prueba");
        u.setApellidos(prefijo + " Integración");
        u.setCorreoInstitucional(prefijo + "-" + UUID.randomUUID().toString().substring(0, 8) + "@uv.mx");
        u.setPasswordHash(encoder.encode(PASSWORD));
        u.setTipoUsuario(TipoUsuario.PERSONAL);
        u.setCorreoVerificado(true);
        u.setActivo(true);
        u.setRol(rol);
        return usuarios.saveAndFlush(u);
    }

    protected Usuario usuario(String prefijo) {
        return usuario(prefijo, Rol.USUARIO);
    }

    protected Categoria categoria() {
        return categorias.findByActivaTrueAndCategoriaPadreIsNullOrderByNombre().get(0);
    }

    protected Publicacion publicacion(Usuario dueno) {
        Publicacion p = new Publicacion();
        p.setUsuario(dueno);
        p.setCategoria(categoria());
        p.setTipo(TipoOferta.VENTA);
        p.setTitulo("Calculadora de prueba " + UUID.randomUUID().toString().substring(0, 6));
        p.setDescripcion("Publicación creada por una prueba de integración.");
        p.setPrecio(new BigDecimal("150.00"));
        p.setEstado(EstadoPublicacion.ACTIVA);
        return publicaciones.saveAndFlush(p);
    }

    protected Reporte reporte(Usuario reportante, Publicacion p, String motivo) {
        Reporte r = new Reporte();
        r.setReportante(reportante);
        r.setPublicacion(p);
        r.setMotivo(motivo);
        r.setDescripcion("Detalle del reporte de prueba.");
        return reportes.saveAndFlush(r);
    }

    protected Publicacion recargar(Publicacion p) {
        return publicaciones.findById(p.getId()).orElseThrow();
    }

    protected Usuario recargar(Usuario u) {
        return usuarios.findById(u.getId()).orElseThrow();
    }
}
