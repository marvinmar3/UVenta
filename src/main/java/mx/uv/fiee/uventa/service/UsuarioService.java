package mx.uv.fiee.uventa.service;

import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.CompletarRegistroForm;
import mx.uv.fiee.uventa.model.Carrera;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.TipoUsuario;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.CarreraRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.validation.CorreoUv;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    public static final int ANIO_MIN_EGRESO = 1990;

    private final UsuarioRepository usuarios;
    private final CarreraRepository carreras;

    @Value("${uventa.admin.correos:}")
    private String correosAdministrador = "";

    @Value("${uventa.cupo.bloque-inicial:5}")
    private int cupoInicial = 5;

    public List<Integer> aniosEgreso() {
        return IntStream.rangeClosed(ANIO_MIN_EGRESO, Year.now().getValue())
                .boxed().sorted(Comparator.reverseOrder()).toList();
    }

    @Transactional
    public Usuario provisionarDesdeMicrosoft(String correo, String nombre, String apellidos,
                                              CorreoUv.Info informacion) {
        String correoNormalizado = correo.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarios.findByCorreoInstitucionalIgnoreCase(correoNormalizado)
                .orElseGet(Usuario::new);
        boolean esNuevo = usuario.getId() == null;

        if (esNuevo) {
            if (cupoInicial < 0) throw new IllegalStateException("uventa.cupo.bloque-inicial no puede ser negativo.");
            usuario.setCupoPublicaciones(cupoInicial);
        }

        if (esNuevo && informacion.matricula() != null
                && usuarios.existsByMatricula(informacion.matricula())) {
            throw new MatriculaDuplicadaException();
        }

        usuario.setCorreoInstitucional(correoNormalizado);
        usuario.setNombre(nombre.trim());
        usuario.setApellidos(apellidos.trim());
        switch (informacion.tipo()) {
            case ESTUDIANTE -> {
                usuario.setTipoUsuario(TipoUsuario.ESTUDIANTE);
                usuario.setAnioEgreso(null);
                if (informacion.matricula() != null) {
                    usuario.setMatricula(informacion.matricula());
                }
            }
            case EGRESADO -> {
                usuario.setTipoUsuario(TipoUsuario.EGRESADO);
                usuario.setMatricula(null);
            }
            case PERSONAL -> {
                usuario.setTipoUsuario(TipoUsuario.PERSONAL);
                usuario.setMatricula(null);
                usuario.setAnioEgreso(null);
                usuario.setCarrera(null);
            }
        }
        usuario.setCorreoVerificado(true);
        if (esAdministrador(correoNormalizado)) {
            usuario.setRol(Rol.ADMIN);
        }
        return usuarios.save(usuario);
    }

    @Transactional(readOnly = true)
    public boolean perfilCompleto(String correo) {
        return usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .map(this::perfilCompleto)
                .orElse(false);
    }

    public boolean perfilCompleto(Usuario usuario) {
        return switch (usuario.getTipoUsuario()) {
            case ESTUDIANTE -> usuario.getCarrera() != null;
            case EGRESADO -> usuario.getCarrera() != null
                    && usuario.getAnioEgreso() != null
                    && usuario.getAnioEgreso() >= ANIO_MIN_EGRESO
                    && usuario.getAnioEgreso() <= Year.now().getValue();
            case PERSONAL -> true;
        };
    }

    @Transactional
    public Usuario completarPerfil(String correo, CompletarRegistroForm formulario) {
        Usuario usuario = usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró la cuenta institucional."));

        switch (usuario.getTipoUsuario()) {
            case ESTUDIANTE -> {
                usuario.setCarrera(carreraObligatoria(formulario.getIdCarrera()));
                usuario.setAnioEgreso(null);
            }
            case EGRESADO -> {
                usuario.setCarrera(carreraObligatoria(formulario.getIdCarrera()));
                Integer anio = formulario.getAnioEgreso();
                if (anio == null || anio < ANIO_MIN_EGRESO || anio > Year.now().getValue()) {
                    throw new CuentaException("anioEgreso", "Elige un año de egreso válido.");
                }
                usuario.setAnioEgreso(anio);
            }
            case PERSONAL -> {
                usuario.setCarrera(null);
                usuario.setAnioEgreso(null);
            }
        }
        String telefono = formulario.getTelefono();
        usuario.setTelefono(telefono == null || telefono.isBlank() ? null : telefono.trim());
        return usuarios.save(usuario);
    }

    private Carrera carreraObligatoria(Long id) {
        if (id == null) throw new CuentaException("idCarrera", "Elige tu carrera.");
        return carreras.findById(id)
                .filter(Carrera::isActiva)
                .orElseThrow(() -> new CuentaException("idCarrera", "Elige una carrera de la lista."));
    }

    private boolean esAdministrador(String correo) {
        return List.of(correosAdministrador.split(",")).stream()
                .map(String::trim)
                .map(c -> c.toLowerCase(Locale.ROOT))
                .anyMatch(correo::equals);
    }
}
