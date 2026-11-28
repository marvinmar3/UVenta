package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class PasswordForm {
    @NotBlank(message = "Escribe tu contraseña actual.")
    private String actual;

    @NotBlank(message = "Escribe la nueva contraseña.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener al menos 8 caracteres y no más de 72.")
    private String nueva;

    @NotBlank(message = "Repite la nueva contraseña.")
    private String confirmar;
}
