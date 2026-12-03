package mx.uv.fiee.uventa.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class ProcesadorImagenTest {
    private static final String WEBP_1X1 =
            "UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA";

    @ParameterizedTest
    @ValueSource(strings = {"jpeg", "png", "gif", "bmp"})
    void normalizaFormatosCompatibles(String formato) throws Exception {
        byte[] entrada = imagen(formato);

        byte[] salida = ProcesadorImagen.aJpeg(entrada);

        assertThat(ProcesadorImagen.esJpeg(salida)).isTrue();
        BufferedImage normalizada = ImageIO.read(new java.io.ByteArrayInputStream(salida));
        assertThat(normalizada.getWidth()).isEqualTo(2);
        assertThat(normalizada.getHeight()).isEqualTo(2);
    }

    @Test
    void normalizaWebpValido() throws Exception {
        byte[] entrada = Base64.getDecoder().decode(WEBP_1X1);

        byte[] salida = ProcesadorImagen.aJpeg(entrada);

        assertThat(ProcesadorImagen.esJpeg(salida)).isTrue();
    }

    @Test
    void rechazaArchivoInvalidoConErrorDeImagen() {
        assertThatThrownBy(() -> ProcesadorImagen.aJpeg("not an image".getBytes()))
                .isInstanceOf(ImagenInvalidaException.class)
                .hasMessageContaining("Formato de imagen");
    }

    @Test
    void informaCuandoLaFotoHeicNoFueConvertidaEnElCliente() {
        byte[] heic = new byte[] {0, 0, 0, 16, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c'};

        assertThatThrownBy(() -> ProcesadorImagen.aJpeg(heic))
                .isInstanceOf(ImagenInvalidaException.class)
                .hasMessageContaining("HEIC/HEIF");
    }

    private static byte[] imagen(String formato) throws Exception {
        BufferedImage imagen = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        imagen.setRGB(0, 0, 0x123456);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        assertThat(ImageIO.write(imagen, formato, salida)).isTrue();
        return salida.toByteArray();
    }
}
