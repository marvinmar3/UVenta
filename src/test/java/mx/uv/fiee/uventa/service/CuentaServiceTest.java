package mx.uv.fiee.uventa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import mx.uv.fiee.uventa.dto.PasswordForm;
import mx.uv.fiee.uventa.dto.PerfilForm;
import mx.uv.fiee.uventa.model.Carrera;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CarreraRepository;
import mx.uv.fiee.uventa.repository.FavoritoRepository;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class CuentaServiceTest {

    private static final String CORREO = "zs21000001@estudiantes.uv.mx";
    private static final String PASS = "secreta123";

    @Mock UsuarioRepository usuarios;
    @Mock CarreraRepository carreras;
    @Mock PublicacionRepository publicaciones;
    @Mock FavoritoRepository favoritos;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // rápido para pruebas
    private CuentaService servicio;
    private Usuario yo;

    @BeforeEach
    void preparar() {
        servicio = new CuentaService(usuarios, carreras, publicaciones, favoritos, encoder);
        yo = new Usuario();
        yo.setId(1L);
        yo.setNombre("Ana");
        yo.setApellidos("López");
        yo.setCorreoInstitucional(CORREO);
        yo.setTipoUsuario(TipoUsuario.ESTUDIANTE);
        yo.setPasswordHash(encoder.encode(PASS));
        lenient().when(usuarios.findByCorreoInstitucionalIgnoreCase(CORREO)).thenReturn(Optional.of(yo));
    }

    // ------------------------------------------------------------ perfil

    @Test
    void actualizaNombreTelefonoYCarrera() {
        Carrera carrera = carrera(3L, true);
        when(carreras.findById(3L)).thenReturn(Optional.of(carrera));

        PerfilForm f = perfil("  Ana María ", " López Pérez ", " 228 123 4567 ", 3L);
        servicio.actualizarPerfil(CORREO, f);

        assertThat(yo.getNombre()).isEqualTo("Ana María");
        assertThat(yo.getApellidos()).isEqualTo("López Pérez");
        assertThat(yo.getTelefono()).isEqualTo("228 123 4567");
        assertThat(yo.getCarrera()).isSameAs(carrera);
    }

    @Test
    void telefonoVacioSeGuardaComoNulo() {
        when(carreras.findById(3L)).thenReturn(Optional.of(carrera(3L, true)));
        yo.setTelefono("2281234567");

        servicio.actualizarPerfil(CORREO, perfil("Ana", "López", "  ", 3L));

        assertThat(yo.getTelefono()).isNull();
    }

    @Test
    void estudianteSinCarreraEsError() {
        assertThatThrownBy(() -> servicio.actualizarPerfil(CORREO, perfil("Ana", "López", null, null)))
                .isInstanceOf(CuentaException.class)
                .extracting(e -> ((CuentaException) e).getCampo()).isEqualTo("idCarrera");
    }

    @Test
    void carreraInactivaEsError() {
        when(carreras.findById(9L)).thenReturn(Optional.of(carrera(9L, false)));
        assertThatThrownBy(() -> servicio.actualizarPerfil(CORREO, perfil("Ana", "López", null, 9L)))
                .isInstanceOf(CuentaException.class);
    }

    @Test
    void egresadoRequiereAnioValido() {
        yo.setTipoUsuario(TipoUsuario.EGRESADO);
        PerfilForm f = perfil("Ana", "López", null, 3L);
        f.setAnioEgreso(1800);
        assertThatThrownBy(() -> servicio.actualizarPerfil(CORREO, f))
                .isInstanceOf(CuentaException.class)
                .extracting(e -> ((CuentaException) e).getCampo()).isEqualTo("anioEgreso");
    }

    @Test
    void personalNoNecesitaCarrera() {
        yo.setTipoUsuario(TipoUsuario.PERSONAL);
        servicio.actualizarPerfil(CORREO, perfil("Luis", "Ruiz", null, null));
        assertThat(yo.getNombre()).isEqualTo("Luis");
        verify(carreras, never()).findById(anyLong());
    }

    // -------------------------------------------------------- contraseña

    @Test
    void cambiaLaContrasena() {
        servicio.cambiarPassword(CORREO, pass(PASS, "nuevaClave99", "nuevaClave99"));
        assertThat(encoder.matches("nuevaClave99", yo.getPasswordHash())).isTrue();
    }

    @Test
    void rechazaContrasenaActualIncorrecta() {
        String antes = yo.getPasswordHash();
        assertThatThrownBy(() -> servicio.cambiarPassword(CORREO, pass("otra", "nuevaClave99", "nuevaClave99")))
                .isInstanceOf(CuentaException.class)
                .extracting(e -> ((CuentaException) e).getCampo()).isEqualTo("actual");
        assertThat(yo.getPasswordHash()).isEqualTo(antes);
    }

    @Test
    void rechazaConfirmacionDistinta() {
        assertThatThrownBy(() -> servicio.cambiarPassword(CORREO, pass(PASS, "nuevaClave99", "nuevaClave98")))
                .isInstanceOf(CuentaException.class)
                .extracting(e -> ((CuentaException) e).getCampo()).isEqualTo("confirmar");
    }

    @Test
    void rechazaRepetirLaMisma() {
        assertThatThrownBy(() -> servicio.cambiarPassword(CORREO, pass(PASS, PASS, PASS)))
                .isInstanceOf(CuentaException.class)
                .extracting(e -> ((CuentaException) e).getCampo()).isEqualTo("nueva");
    }

    // -------------------------------------------------------- desactivar

    @Test
    void desactivaYPausaPublicaciones() {
        when(publicaciones.cambiarEstadoDeUsuario(eq(1L), anyCollection(), eq(EstadoPublicacion.PAUSADA), any()))
                .thenReturn(2);

        assertThat(servicio.desactivar(CORREO, PASS)).isEqualTo(2);
        assertThat(yo.isActivo()).isFalse();
    }

    @Test
    void noDesactivaConContrasenaIncorrecta() {
        assertThatThrownBy(() -> servicio.desactivar(CORREO, "mal"))
                .isInstanceOf(CuentaException.class);
        assertThat(yo.isActivo()).isTrue();
        verify(publicaciones, never()).cambiarEstadoDeUsuario(anyLong(), anyCollection(), any(), any());
    }

    // ------------------------------------------------------------ ayudas

    private static Carrera carrera(Long id, boolean activa) {
        Carrera c = new Carrera();
        c.setId(id);
        c.setNombre("Ingeniería Informática");
        c.setActiva(activa);
        return c;
    }

    private static PerfilForm perfil(String nombre, String apellidos, String tel, Long carrera) {
        PerfilForm f = new PerfilForm();
        f.setNombre(nombre);
        f.setApellidos(apellidos);
        f.setTelefono(tel);
        f.setIdCarrera(carrera);
        return f;
    }

    private static PasswordForm pass(String actual, String nueva, String confirmar) {
        PasswordForm f = new PasswordForm();
        f.setActual(actual);
        f.setNueva(nueva);
        f.setConfirmar(confirmar);
        return f;
    }
}
