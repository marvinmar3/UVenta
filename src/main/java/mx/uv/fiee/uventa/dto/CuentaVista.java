package mx.uv.fiee.uventa.dto;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import lombok.Builder;
import lombok.Getter;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.util.Formato;

/** Datos de solo lectura de la cuenta, listos para la vista. */
@Getter @Builder
public class CuentaVista {
    private static final DateTimeFormatter MES_ANIO =
            DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("es-MX"))
                    .withZone(ZoneId.of("America/Mexico_City"));

    private final String nombreCompleto;
    private final String iniciales;
    private final String correo;
    private final boolean verificado;
    private final TipoUsuario tipo;
    private final String matricula;
    private final String carrera;
    private final Integer anioEgreso;
    private final String telefono;
    private final boolean admin;
    private final boolean colaboradorFiee;
    private final Instant fechaRegistro;
    private final long publicacionesActivas;
    private final long favoritos;

    public String getTipoTexto() {
        return switch (tipo) {
            case ESTUDIANTE -> "Estudiante";
            case EGRESADO -> "Egresado";
            case PERSONAL -> "Personal UV";
        };
    }

    /** "Miembro desde noviembre de 2026". */
    public String getMiembroDesde() {
        return fechaRegistro == null ? null : MES_ANIO.format(fechaRegistro);
    }

    /** Estudiantes y egresados tienen carrera; el personal no. */
    public boolean isConCarrera() {
        return tipo != TipoUsuario.PERSONAL;
    }

    public static CuentaVista de(Usuario u, long publicacionesActivas, long favoritos) {
        return CuentaVista.builder()
                .nombreCompleto(u.getNombre() + " " + u.getApellidos())
                .iniciales(Formato.iniciales(u.getNombre(), u.getApellidos()))
                .correo(u.getCorreoInstitucional())
                .verificado(u.isCorreoVerificado())
                .tipo(u.getTipoUsuario())
                .matricula(u.getMatricula())
                .carrera(u.getCarrera() == null ? null : u.getCarrera().getNombre())
                .anioEgreso(u.getAnioEgreso())
                .telefono(u.getTelefono())
                .admin(u.getRol() == Rol.ADMIN)
                .colaboradorFiee(u.isColaboradorFiee())
                .fechaRegistro(u.getFechaRegistro())
                .publicacionesActivas(publicacionesActivas)
                .favoritos(favoritos)
                .build();
    }
}
