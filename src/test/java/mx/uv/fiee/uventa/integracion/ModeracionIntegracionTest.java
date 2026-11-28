package mx.uv.fiee.uventa.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import mx.uv.fiee.uventa.dto.CategoriaForm;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.Reporte;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.service.AdminException;
import mx.uv.fiee.uventa.service.AdminService;
import mx.uv.fiee.uventa.service.CatalogoService;
import mx.uv.fiee.uventa.service.CuentaService;
import mx.uv.fiee.uventa.service.FavoritoService;
import mx.uv.fiee.uventa.service.PublicacionService;
import mx.uv.fiee.uventa.repository.FavoritoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

/** Reglas de moderación, cuentas y categorías probadas contra la base de datos real. */
class ModeracionIntegracionTest extends IntegracionBase {

    @Autowired AdminService admin;
    @Autowired PublicacionService publicacionService;
    @Autowired CatalogoService catalogo;
    @Autowired CuentaService cuentas;
    @Autowired FavoritoService favoritoService;
    @Autowired FavoritoRepository favoritos;

    Usuario adm;
    Usuario vendedor;
    Usuario comprador;
    Publicacion pub;

    @BeforeEach
    void datos() {
        adm = usuario("admin", Rol.ADMIN);
        vendedor = usuario("vendedor");
        comprador = usuario("comprador");
        pub = publicacion(vendedor);
    }

    // ---------------------------------------------------------------- reportes

    @Test
    void ocultarPorReporteCierraTodosLosReportesYBloqueaReactivar() {
        Reporte r1 = reporte(comprador, pub, "Posible fraude o estafa");
        Reporte r2 = reporte(usuario("otro"), pub, "Contenido inapropiado u ofensivo");

        String msg = admin.ocultarPorReporte(r1.getId(), adm.getCorreoInstitucional(), "Precio engañoso");
        assertThat(msg).contains("2 reportes resueltos");

        Publicacion p = recargar(pub);
        assertThat(p.isOcultaPorModeracion()).isTrue();
        assertThat(p.getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);
        assertThat(p.getMotivoModeracion()).isEqualTo("Precio engañoso");

        for (Long id : new Long[] {r1.getId(), r2.getId()}) {
            Reporte r = reportes.findById(id).orElseThrow();
            assertThat(r.getEstado()).isEqualTo(AdminService.RESUELTO);
            assertThat(r.getAdmin().getId()).isEqualTo(adm.getId());
            assertThat(r.getFechaResolucion()).isNotNull();
        }

        // El dueño ya no puede reactivarla ni finalizarla...
        String respuesta = publicacionService.cambiarEstado(pub.getId(), vendedor.getCorreoInstitucional(), "activar");
        assertThat(respuesta).contains("moderación");
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);

        // ...y los demás no la ven, pero un administrador sí.
        assertThatThrownBy(() -> catalogo.detalle(pub.getId(), comprador.getCorreoInstitucional()))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(catalogo.detalle(pub.getId(), adm.getCorreoInstitucional(), true).isOculta()).isTrue();
    }

    @Test
    void descartarReporteNoTocaLaPublicacion() {
        Reporte r = reporte(comprador, pub, "Otro motivo");
        admin.descartarReporte(r.getId(), adm.getCorreoInstitucional(), null);

        Reporte guardado = reportes.findById(r.getId()).orElseThrow();
        assertThat(guardado.getEstado()).isEqualTo(AdminService.REVISADO);
        assertThat(guardado.getResolucion()).isNotBlank();
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.ACTIVA);

        assertThatThrownBy(() -> admin.descartarReporte(r.getId(), adm.getCorreoInstitucional(), null))
                .isInstanceOf(AdminException.class);
    }

    @Test
    void restaurarPermiteQueElDuenoLaActiveDeNuevo() {
        admin.ocultarPublicacion(pub.getId(), adm.getCorreoInstitucional(), null);
        admin.restaurarPublicacion(pub.getId(), adm.getCorreoInstitucional());

        Publicacion p = recargar(pub);
        assertThat(p.isOcultaPorModeracion()).isFalse();
        assertThat(p.getMotivoModeracion()).isNull();

        publicacionService.cambiarEstado(pub.getId(), vendedor.getCorreoInstitucional(), "activar");
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.ACTIVA);
    }

    @Test
    void elDuenoSiPuedeEliminarUnaPublicacionOculta() {
        admin.ocultarPublicacion(pub.getId(), adm.getCorreoInstitucional(), "Spam");
        publicacionService.cambiarEstado(pub.getId(), vendedor.getCorreoInstitucional(), "eliminar");
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.ELIMINADA);
    }

    @Test
    void unUsuarioNormalNoPuedeModerar() {
        assertThatThrownBy(() -> admin.ocultarPublicacion(pub.getId(), comprador.getCorreoInstitucional(), null))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(recargar(pub).isOcultaPorModeracion()).isFalse();
    }

    @Test
    void lasOcultasAparecenEnElFiltroYEnLasEstadisticas() {
        reporte(comprador, pub, "Posible fraude o estafa");
        assertThat(admin.publicaciones(pub.getTitulo(), "reportadas"))
                .singleElement().satisfies(v -> assertThat(v.getReportesAbiertos()).isEqualTo(1));
        assertThat(admin.estadisticas().getReportesAbiertos()).isPositive();

        admin.ocultarPublicacion(pub.getId(), adm.getCorreoInstitucional(), null);
        assertThat(admin.publicaciones(pub.getTitulo(), "ocultas")).hasSize(1);
        assertThat(admin.publicaciones(pub.getTitulo(), "reportadas")).isEmpty();
    }

    // ---------------------------------------------------------------- usuarios

    @Test
    void desactivarPausaSusPublicacionesYReactivarDevuelveElAcceso() {
        Publicacion otra = publicacion(vendedor);
        admin.desactivarUsuario(vendedor.getId(), adm.getCorreoInstitucional());

        assertThat(recargar(vendedor).isActivo()).isFalse();
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);
        assertThat(recargar(otra).getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);
        assertThat(admin.usuarios(vendedor.getCorreoInstitucional(), "inactivos", adm.getCorreoInstitucional())).hasSize(1);

        admin.activarUsuario(vendedor.getId(), adm.getCorreoInstitucional());
        assertThat(recargar(vendedor).isActivo()).isTrue();
        // Sus publicaciones siguen pausadas: él decide cuáles reactivar.
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);
    }

    @Test
    void reactivaUnaCuentaQueSuDuenoDesactivo() {
        cuentas.desactivar(vendedor.getCorreoInstitucional(), PASSWORD);
        assertThat(recargar(vendedor).isActivo()).isFalse();
        assertThat(recargar(pub).getEstado()).isEqualTo(EstadoPublicacion.PAUSADA);

        admin.activarUsuario(vendedor.getId(), adm.getCorreoInstitucional());
        assertThat(recargar(vendedor).isActivo()).isTrue();
    }

    @Test
    void unAdminNoPuedeModificarSuPropiaCuenta() {
        assertThatThrownBy(() -> admin.desactivarUsuario(adm.getId(), adm.getCorreoInstitucional()))
                .isInstanceOf(AdminException.class);
        assertThatThrownBy(() -> admin.cambiarRol(adm.getId(), adm.getCorreoInstitucional()))
                .isInstanceOf(AdminException.class);
        assertThat(recargar(adm).getRol()).isEqualTo(Rol.ADMIN);
    }

    @Test
    void cambiarRolAlternaEntreUsuarioYAdmin() {
        admin.cambiarRol(comprador.getId(), adm.getCorreoInstitucional());
        assertThat(recargar(comprador).getRol()).isEqualTo(Rol.ADMIN);
        admin.cambiarRol(comprador.getId(), adm.getCorreoInstitucional());
        assertThat(recargar(comprador).getRol()).isEqualTo(Rol.USUARIO);
    }

    @Test
    void noSeNombraAdminAUnaCuentaDesactivada() {
        admin.desactivarUsuario(comprador.getId(), adm.getCorreoInstitucional());
        assertThatThrownBy(() -> admin.cambiarRol(comprador.getId(), adm.getCorreoInstitucional()))
                .isInstanceOf(AdminException.class);
    }

    // -------------------------------------------------------------- categorías

    @Test
    void noPermiteCategoriasConNombreRepetido() {
        CategoriaForm f = new CategoriaForm();
        f.setNombre("  " + categoria().getNombre().toUpperCase() + " ");
        f.setIcono("bi-book");
        assertThatThrownBy(() -> admin.guardarCategoria(f)).isInstanceOf(AdminException.class);
    }

    @Test
    void creaEditaYDesactivaUnaCategoria() {
        CategoriaForm f = new CategoriaForm();
        f.setNombre("Instrumentos   musicales");
        f.setIcono("bi-music-note");
        admin.guardarCategoria(f);

        var creada = categorias.findAllByOrderByNombreAsc().stream()
                .filter(c -> c.getNombre().equals("Instrumentos musicales")).findFirst().orElseThrow();
        assertThat(creada.isActiva()).isTrue();

        CategoriaForm edicion = admin.formulario(creada.getId());
        edicion.setDescripcion("Guitarras, teclados y más");
        admin.guardarCategoria(edicion);   // mismo nombre, misma categoría: no es repetido
        assertThat(categorias.findById(creada.getId()).orElseThrow().getDescripcion()).isEqualTo("Guitarras, teclados y más");

        admin.cambiarCategoria(creada.getId(), false);
        assertThat(categorias.findByActivaTrueAndCategoriaPadreIsNullOrderByNombre())
                .noneMatch(c -> c.getId().equals(creada.getId()));
    }

    // --------------------------------------------------------------- favoritos

    @Test
    void guardarDosVecesElMismoFavoritoNoDuplica() {
        favoritoService.marcar(pub.getId(), comprador.getCorreoInstitucional(), true);
        favoritoService.marcar(pub.getId(), comprador.getCorreoInstitucional(), true);
        assertThat(favoritos.countByIdUsuarioId(comprador.getId())).isEqualTo(1);
        assertThat(favoritoService.vecesGuardada(pub.getId())).isEqualTo(1);
    }
}
