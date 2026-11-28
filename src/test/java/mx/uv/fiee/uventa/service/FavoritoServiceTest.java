package mx.uv.fiee.uventa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.FavoritoRepository;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class FavoritoServiceTest {

    private static final String CORREO = "zs21000001@estudiantes.uv.mx";

    @Mock FavoritoRepository favoritos;
    @Mock PublicacionRepository publicaciones;
    @Mock UsuarioRepository usuarios;
    @InjectMocks FavoritoService servicio;

    private Usuario yo;
    private Usuario otro;

    @BeforeEach
    void preparar() {
        yo = usuario(1L);
        otro = usuario(2L);
        lenient().when(usuarios.findByCorreoInstitucionalIgnoreCase(CORREO)).thenReturn(Optional.of(yo));
    }

    @Test
    void guardaUnaPublicacionAjena() {
        when(publicaciones.findById(10L)).thenReturn(Optional.of(publicacion(10L, otro, EstadoPublicacion.ACTIVA)));

        assertThat(servicio.marcar(10L, CORREO, true)).isTrue();
        verify(favoritos).agregar(1L, 10L);
    }

    @Test
    void sePuedeGuardarUnaReservada() {
        when(publicaciones.findById(10L)).thenReturn(Optional.of(publicacion(10L, otro, EstadoPublicacion.RESERVADA)));

        assertThat(servicio.marcar(10L, CORREO, true)).isTrue();
        verify(favoritos).agregar(1L, 10L);
    }

    @Test
    void noPermiteGuardarLaPropia() {
        when(publicaciones.findById(10L)).thenReturn(Optional.of(publicacion(10L, yo, EstadoPublicacion.ACTIVA)));

        assertThatThrownBy(() -> servicio.marcar(10L, CORREO, true))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(favoritos, never()).agregar(anyLong(), anyLong());
    }

    @Test
    void noPermiteGuardarUnaPausada() {
        when(publicaciones.findById(10L)).thenReturn(Optional.of(publicacion(10L, otro, EstadoPublicacion.PAUSADA)));

        assertThatThrownBy(() -> servicio.marcar(10L, CORREO, true))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verify(favoritos, never()).agregar(anyLong(), anyLong());
    }

    @Test
    void quitarNoRevisaLaPublicacion() {
        // Se puede quitar aunque la publicación ya no esté visible.
        assertThat(servicio.marcar(10L, CORREO, false)).isFalse();
        verify(favoritos).quitar(1L, 10L);
        verify(publicaciones, never()).findById(anyLong());
    }

    @Test
    void idsSinSesionEsVacio() {
        assertThat(servicio.ids(null)).isEmpty();
    }

    @Test
    void idsDelUsuario() {
        when(favoritos.idsDe(1L)).thenReturn(List.of(10L, 11L));
        assertThat(servicio.ids(CORREO)).containsExactlyInAnyOrder(10L, 11L);
    }

    private static Usuario usuario(Long id) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNombre("Nombre");
        u.setApellidos("Apellido");
        return u;
    }

    private static Publicacion publicacion(Long id, Usuario duenio, EstadoPublicacion estado) {
        Publicacion p = new Publicacion();
        p.setId(id);
        p.setUsuario(duenio);
        p.setEstado(estado);
        return p;
    }
}
