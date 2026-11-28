package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Alta o edición de una categoría desde el panel de administración. */
@Getter @Setter
public class CategoriaForm {
    /** Vacío al crear; con valor al editar. */
    private Long id;

    @NotBlank(message = "Escribe el nombre de la categoría.")
    @Size(max = 100, message = "Máximo 100 caracteres.")
    private String nombre;

    @Size(max = 300, message = "Máximo 300 caracteres.")
    private String descripcion;

    @NotBlank(message = "Elige un icono.")
    @Pattern(regexp = "bi-[a-z0-9-]{1,37}", message = "Usa una clase de Bootstrap Icons, por ejemplo bi-book.")
    private String icono = "bi-grid";
}
