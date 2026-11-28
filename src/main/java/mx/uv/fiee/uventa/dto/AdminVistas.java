package mx.uv.fiee.uventa.dto;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/** Objetos de solo lectura que pintan las pantallas del panel de administración. */
public final class AdminVistas {
    private AdminVistas() { }

    /** Par etiqueta/valor para tablas y barras de las estadísticas. */
    @Value
    public static class Conteo {
        String etiqueta;
        long total;
        /** Porcentaje respecto al mayor de la lista (para dibujar la barra). */
        int porcentaje;
        String clase;
    }

    @Value @Builder
    public static class Estadisticas {
        long usuarios;
        long usuariosActivos;
        long usuariosNuevos30;
        long administradores;
        long publicaciones;
        long publicacionesNuevas30;
        long publicacionesOcultas;
        long reportesAbiertos;
        List<Conteo> porEstado;
        List<Conteo> porCategoria;
        List<Reporte> reportesRecientes;
    }

    @Value @Builder
    public static class Reporte {
        Long id;
        String motivo;
        String descripcion;
        String estado;
        String hace;
        String reportante;
        Long publicacionId;
        String publicacionTitulo;
        String publicacionEstado;
        String publicacionClase;
        boolean publicacionOculta;
        String vendedor;
        Long vendedorId;
        String admin;
        String resolucion;
        String resueltoHace;
    }

    @Value @Builder
    public static class Publicacion {
        Long id;
        String titulo;
        String categoria;
        String vendedor;
        String vendedorCorreo;
        String estado;
        String clase;
        boolean oculta;
        String motivoModeracion;
        long reportesAbiertos;
        String hace;
        String precioTexto;
    }

    @Value @Builder
    public static class Usuario {
        Long id;
        String nombre;
        String iniciales;
        String correo;
        String tipo;
        String matricula;
        String carrera;
        boolean activo;
        boolean verificado;
        boolean admin;
        boolean yo;
        long publicacionesVigentes;
        String miembroDesde;
    }

    @Value @Builder
    public static class Categoria {
        Long id;
        String nombre;
        String descripcion;
        String icono;
        boolean activa;
        long publicaciones;
    }
}
