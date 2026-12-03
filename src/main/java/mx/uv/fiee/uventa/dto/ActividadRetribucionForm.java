package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import mx.uv.fiee.uventa.model.ActividadRetribucion;

@Getter @Setter
public class ActividadRetribucionForm {
    private Long id;

    @NotBlank(message = "Escribe el eje de la actividad.")
    @Size(max = 40, message = "El eje no puede superar 40 caracteres.")
    private String eje;

    @NotBlank(message = "Escribe el nombre de la actividad.")
    @Size(max = 140, message = "El título no puede superar 140 caracteres.")
    private String titulo;

    @NotBlank(message = "Escribe una descripción.")
    @Size(max = 600, message = "La descripción no puede superar 600 caracteres.")
    private String descripcion;

    @NotBlank(message = "Indica el área responsable.")
    @Size(max = 140, message = "El área no puede superar 140 caracteres.")
    private String areaResponsable;

    @NotBlank(message = "Escribe las instrucciones para realizar la actividad.")
    @Size(max = 600, message = "Las instrucciones no pueden superar 600 caracteres.")
    private String instrucciones;

    @Min(value = 1, message = "El bloque debe otorgar al menos una publicación.")
    private int publicacionesOtorgadas = 5;

    public static ActividadRetribucionForm de(ActividadRetribucion actividad) {
        ActividadRetribucionForm form = new ActividadRetribucionForm();
        form.setId(actividad.getId());
        form.setEje(actividad.getEje());
        form.setTitulo(actividad.getTitulo());
        form.setDescripcion(actividad.getDescripcion());
        form.setAreaResponsable(actividad.getAreaResponsable());
        form.setInstrucciones(actividad.getInstrucciones());
        form.setPublicacionesOtorgadas(actividad.getPublicacionesOtorgadas());
        return form;
    }
}
