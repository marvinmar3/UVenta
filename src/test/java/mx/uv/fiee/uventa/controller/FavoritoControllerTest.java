package mx.uv.fiee.uventa.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** El regreso tras guardar sin JavaScript nunca debe salir del sitio. */
class FavoritoControllerTest {

    @Test
    void conservaRutaYConsulta() {
        assertThat(FavoritoController.volverA("http://localhost:8080/?q=libro&page=2")).isEqualTo("/?q=libro&page=2");
        assertThat(FavoritoController.volverA("http://localhost:8080/publicacion/5")).isEqualTo("/publicacion/5");
    }

    @Test
    void ignoraElDominio() {
        assertThat(FavoritoController.volverA("https://sitio-malo.com/robar")).isEqualTo("/robar");
    }

    @Test
    void rutaConDobleDiagonalNoSeUsa() {
        assertThat(FavoritoController.volverA("//sitio-malo.com/x")).isEqualTo("/x");
        assertThat(FavoritoController.volverA("http://localhost//sitio-malo.com")).isEqualTo("/favoritos");
    }

    @Test
    void valoresRarosVanAFavoritos() {
        assertThat(FavoritoController.volverA(null)).isEqualTo("/favoritos");
        assertThat(FavoritoController.volverA("no es una url")).isEqualTo("/favoritos");
        assertThat(FavoritoController.volverA("mailto:a@b.c")).isEqualTo("/favoritos");
    }
}
