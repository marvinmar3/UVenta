package mx.uv.fiee.uventa.dto;

import lombok.Builder;
import lombok.Getter;

@Getter @Builder
public class CupoPublicaciones {
    private final int consumidas;
    private final int total;
    private final int disponibles;
    private final boolean ilimitado;
    private final boolean colaboradorFiee;

    public boolean isAvisoPreventivo() {
        return !ilimitado && disponibles > 0 && disponibles <= 2;
    }

    public boolean isAgotado() {
        return !ilimitado && disponibles <= 0;
    }

    public int getProgresoPorcentaje() {
        return total <= 0 ? 100 : Math.min(100, (int) (100L * consumidas / total));
    }
}
