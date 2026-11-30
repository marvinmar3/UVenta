package mx.uv.fiee.uventa.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BannerForm {
    private Long id;

    @NotBlank
    @Size(max = 160)
    private String titulo;

    @Size(max = 1000)
    private String enlaceUrl;

    @NotNull
    private LocalDate fechaInicio;

    @NotNull
    private LocalDate fechaFin;

    @Min(0)
    private int orden;
}
