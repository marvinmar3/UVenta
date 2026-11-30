package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import mx.uv.fiee.uventa.model.Usuario;

/**
 * Datos editables del perfil. La identidad proviene de Microsoft; carrera y egreso los valida CuentaService.
 */
@Getter @Setter
public class PerfilForm {
    /** Opcional. Solo dígitos, espacios, guiones, paréntesis y +. */
    @Pattern(regexp = "^$|^[0-9 +()-]{10,20}$", message = "Escribe un teléfono de 10 dígitos (puede llevar lada).")
    private String telefono;

    private Long idCarrera;

    private Integer anioEgreso;

    public static PerfilForm de(Usuario u) {
        PerfilForm f = new PerfilForm();
        f.setTelefono(u.getTelefono());
        f.setIdCarrera(u.getCarrera() == null ? null : u.getCarrera().getId());
        f.setAnioEgreso(u.getAnioEgreso());
        return f;
    }
}
