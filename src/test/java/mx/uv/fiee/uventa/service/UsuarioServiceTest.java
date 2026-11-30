package mx.uv.fiee.uventa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;
import mx.uv.fiee.uventa.dto.CompletarRegistroForm;
import mx.uv.fiee.uventa.model.Carrera;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CarreraRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.validation.CorreoUv;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final String CORREO = "zs21022478@estudiantes.uv.mx";

    @Mock UsuarioRepository usuarios;
    @Mock CarreraRepository carreras;

    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(usuarios, carreras);
        ReflectionTestUtils.setField(servicio, "correosAdministrador", CORREO);
    }

    @Test
    void provisionaUsuarioUvConIdentidadVerificadaYRolConfigurado() {
        when(usuarios.findByCorreoInstitucionalIgnoreCase(CORREO)).thenReturn(Optional.empty());
        when(usuarios.existsByMatricula("S21022478")).thenReturn(false);
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));
        CorreoUv.Info informacion = CorreoUv.analizar(CORREO).orElseThrow();

        Usuario guardado = servicio.provisionarDesdeMicrosoft(CORREO, "Ana", "Pérez", informacion);

        assertThat(guardado.getCorreoInstitucional()).isEqualTo(CORREO);
        assertThat(guardado.getNombre()).isEqualTo("Ana");
        assertThat(guardado.getApellidos()).isEqualTo("Pérez");
        assertThat(guardado.getTipoUsuario()).isEqualTo(TipoUsuario.ESTUDIANTE);
        assertThat(guardado.getMatricula()).isEqualTo("S21022478");
        assertThat(guardado.isCorreoVerificado()).isTrue();
        assertThat(guardado.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(servicio.perfilCompleto(guardado)).isFalse();
    }

    @Test
    void aceptaDominioEstudiantilAunqueElCorreoNoCodifiqueLaMatricula() {
        CorreoUv.Info informacion = CorreoUv.analizar("alumno@estudiantes.uv.mx").orElseThrow();

        assertThat(informacion.tipo()).isEqualTo(CorreoUv.Tipo.ESTUDIANTE);
        assertThat(informacion.matricula()).isNull();
    }

    @Test
    void perfilDeEgresadoExigeCarreraYAnoValido() {
        Usuario egresado = new Usuario();
        egresado.setCorreoInstitucional("egresado@egresados.uv.mx");
        egresado.setTipoUsuario(TipoUsuario.EGRESADO);
        when(usuarios.findByCorreoInstitucionalIgnoreCase(egresado.getCorreoInstitucional()))
                .thenReturn(Optional.of(egresado));
        when(carreras.findById(7L)).thenReturn(Optional.of(carrera(7L)));
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CompletarRegistroForm formulario = new CompletarRegistroForm();
        formulario.setIdCarrera(7L);
        assertThatThrownBy(() -> servicio.completarPerfil(egresado.getCorreoInstitucional(), formulario))
                .isInstanceOf(CuentaException.class)
                .extracting(error -> ((CuentaException) error).getCampo()).isEqualTo("anioEgreso");

        formulario.setAnioEgreso(2020);
        formulario.setTelefono("  ");
        Usuario actualizado = servicio.completarPerfil(egresado.getCorreoInstitucional(), formulario);

        assertThat(actualizado.getCarrera()).isNotNull();
        assertThat(actualizado.getAnioEgreso()).isEqualTo(2020);
        assertThat(actualizado.getTelefono()).isNull();
        assertThat(servicio.perfilCompleto(actualizado)).isTrue();
    }

    private static Carrera carrera(Long id) {
        Carrera carrera = new Carrera();
        carrera.setId(id);
        carrera.setNombre("Ingeniería");
        carrera.setActiva(true);
        return carrera;
    }
}
