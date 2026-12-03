package mx.uv.fiee.uventa.dto;

import java.time.Instant;
import lombok.Builder;
import lombok.Getter;
import mx.uv.fiee.uventa.model.EstadoSolicitudRetribucion;

@Getter @Builder
public class SolicitudRetribucionVista {
    private final Long id;
    private final String folio;
    private final EstadoSolicitudRetribucion estado;
    private final String evidenciaUrl;
    private final String notaUsuario;
    private final String comentarioAdmin;
    private final Instant fechaCreacion;
    private final String actividad;
    private final String eje;
    private final String descripcionActividad;
    private final String areaResponsable;
    private final String instrucciones;
    private final int publicacionesOtorgadas;
    private final String usuario;
    private final String correoUsuario;
}
