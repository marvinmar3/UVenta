package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class CompletarRegistroForm {

    @Pattern(regexp = "^$|^[0-9 +()-]{10,20}$",
            message = "Escribe un teléfono de 10 dígitos (puede llevar lada).")
    private String telefono;

    private Long idCarrera;

    private Integer anioEgreso;
}
