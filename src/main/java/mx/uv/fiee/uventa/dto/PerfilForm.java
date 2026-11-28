package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import mx.uv.fiee.uventa.model.Usuario;

/**
 * Datos que la persona puede cambiar de su perfil. El correo, la matrícula y el tipo de cuenta
 * salen del correo institucional y no se editan. Carrera y año de egreso los valida CuentaService.
 */
@Getter @Setter
public class PerfilForm {
    @NotBlank(message = "Escribe tu nombre.")
    @Size(max = 100, message = "Máximo 100 caracteres.")
    private String nombre;

    @NotBlank(message = "Escribe tus apellidos.")
    @Size(max = 150, message = "Máximo 150 caracteres.")
    private String apellidos;

    /** Opcional. Solo dígitos, espacios, guiones, paréntesis y +. */
    @Pattern(regexp = "^$|^[0-9 +()-]{10,20}$", message = "Escribe un teléfono de 10 dígitos (puede llevar lada).")
    private String telefono;

    private Long idCarrera;

    private Integer anioEgreso;

    public static PerfilForm de(Usuario u) {
        PerfilForm f = new PerfilForm();
        f.setNombre(u.getNombre());
        f.setApellidos(u.getApellidos());
        f.setTelefono(u.getTelefono());
        f.setIdCarrera(u.getCarrera() == null ? null : u.getCarrera().getId());
        f.setAnioEgreso(u.getAnioEgreso());
        return f;
    }
}
