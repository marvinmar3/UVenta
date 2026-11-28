package mx.uv.fiee.uventa.service;

import java.time.Instant;
import java.time.Year;
import java.util.EnumSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.CuentaVista;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CuentaService {

    private static final Set<EstadoPublicacion> VISIBLES =
            EnumSet.of(EstadoPublicacion.ACTIVA, EstadoPublicacion.RESERVADA);

    private final UsuarioRepository usuarios;
    private final CarreraRepository carreras;
    private final PublicacionRepository publicaciones;
    private final FavoritoRepository favoritos;
    private final PasswordEncoder encoder;

    @Transactional(readOnly = true)
    public CuentaVista vista(String correo) {
        Usuario u = usuario(correo);
        if (u.getCarrera() != null) u.getCarrera().getNombre(); // carga la carrera dentro de la transacción
        return CuentaVista.de(u,
                publicaciones.countByUsuarioIdAndEstadoIn(u.getId(), VISIBLES),
                favoritos.countByIdUsuarioId(u.getId()));
    }

    @Transactional(readOnly = true)
    public PerfilForm formulario(String correo) {
        Usuario u = usuario(correo);
        return PerfilForm.de(u);
    }

    @Transactional(readOnly = true)
    public TipoUsuario tipo(String correo) {
        return usuario(correo).getTipoUsuario();
    }

    @Transactional
    public void actualizarPerfil(String correo, PerfilForm f) {
        Usuario u = usuario(correo);
        u.setNombre(f.getNombre().trim());
        u.setApellidos(f.getApellidos().trim());
        String tel = f.getTelefono() == null ? "" : f.getTelefono().trim();
        u.setTelefono(tel.isEmpty() ? null : tel);

        switch (u.getTipoUsuario()) {
            case ESTUDIANTE -> u.setCarrera(carreraObligatoria(f.getIdCarrera()));
            case EGRESADO -> {
                Integer anio = f.getAnioEgreso();
                if (anio == null || anio < UsuarioService.ANIO_MIN_EGRESO || anio > Year.now().getValue()) {
                    throw new CuentaException("anioEgreso", "Elige tu año de egreso.");
                }
                u.setCarrera(carreraObligatoria(f.getIdCarrera()));
                u.setAnioEgreso(anio);
            }
            case PERSONAL -> { /* sin datos académicos */ }
        }
    }

    @Transactional
    public void cambiarPassword(String correo, PasswordForm f) {
        Usuario u = usuario(correo);
        if (!encoder.matches(f.getActual(), u.getPasswordHash())) {
            throw new CuentaException("actual", "La contraseña actual no es correcta.");
        }
        if (!f.getNueva().equals(f.getConfirmar())) {
            throw new CuentaException("confirmar", "Las contraseñas no coinciden.");
        }
        if (encoder.matches(f.getNueva(), u.getPasswordHash())) {
            throw new CuentaException("nueva", "La nueva contraseña debe ser distinta de la actual.");
        }
        u.setPasswordHash(encoder.encode(f.getNueva()));
    }

    /**
     * Desactiva la cuenta: ya no podrá iniciar sesión y sus publicaciones visibles se pausan
     * para que dejen de aparecer en el catálogo. Los datos se conservan (chats, reportes).
     *
     * @return cuántas publicaciones se pausaron
     */
    @Transactional
    public int desactivar(String correo, String password) {
        Usuario u = usuario(correo);
        if (password == null || !encoder.matches(password, u.getPasswordHash())) {
            throw new CuentaException("password", "La contraseña no es correcta.");
        }
        u.setActivo(false);
        usuarios.save(u);
        return publicaciones.cambiarEstadoDeUsuario(u.getId(), VISIBLES, EstadoPublicacion.PAUSADA, Instant.now());
    }

    private Carrera carreraObligatoria(Long id) {
        if (id == null) throw new CuentaException("idCarrera", "Elige tu carrera.");
        return carreras.findById(id)
                .filter(Carrera::isActiva)
                .orElseThrow(() -> new CuentaException("idCarrera", "Elige una carrera de la lista."));
    }

    private Usuario usuario(String correo) {
        return usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
