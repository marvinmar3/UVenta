package mx.uv.fiee.uventa.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import mx.uv.fiee.uventa.dto.TarjetaPublicacion;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import mx.uv.fiee.uventa.model.Favorito;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.FavoritoRepository;
import mx.uv.fiee.uventa.repository.PublicacionRepository;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class FavoritoService {

    /** Lo que se muestra en la página de favoritos. */
    public record MisFavoritos(List<TarjetaPublicacion> disponibles, int noDisponibles) {}

    private final FavoritoRepository favoritos;
    private final PublicacionRepository publicaciones;
    private final UsuarioRepository usuarios;

    /**
     * Guarda o quita una publicación de los favoritos del usuario. Es idempotente:
     * pedir "guardar" dos veces deja un solo registro.
     *
     * @return true si al terminar la publicación queda en favoritos
     */
    @Transactional
    public boolean marcar(Long publicacionId, String correo, boolean guardar) {
        Usuario u = usuario(correo);
        if (!guardar) {
            favoritos.quitar(u.getId(), publicacionId);
            return false;
        }
        Publicacion p = publicaciones.findById(publicacionId)
                .filter(FavoritoService::visible)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (p.getUsuario().getId().equals(u.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes guardar tus propias publicaciones.");
        }
        favoritos.agregar(u.getId(), p.getId());
        return true;
    }

    @Transactional(readOnly = true)
    public boolean esFavorito(Long publicacionId, String correo) {
        return favoritos.existsById(new Favorito.Llave(usuario(correo).getId(), publicacionId));
    }

    /** Ids guardados por el usuario (vacío si no hay sesión). */
    @Transactional(readOnly = true)
    public Set<Long> ids(String correo) {
        if (correo == null) return Set.of();
        return usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .map(u -> (Set<Long>) new HashSet<>(favoritos.idsDe(u.getId())))
                .orElse(Set.of());
    }

    /**
     * Favoritos todavía visibles en el catálogo. Los que el dueño pausó, finalizó o eliminó
     * solo se cuentan, porque su detalle ya no está disponible para otras personas.
     */
    @Transactional(readOnly = true)
    public MisFavoritos deUsuario(String correo) {
        Usuario u = usuario(correo);
        List<Favorito> todos = favoritos.delUsuario(u.getId());
        Set<Long> destacadas = new HashSet<>(publicaciones.idsDestacadasVigentes());
        List<TarjetaPublicacion> disponibles = todos.stream()
                .map(Favorito::getPublicacion)
                .filter(FavoritoService::visible)
                .map(p -> TarjetaPublicacion.de(p, destacadas.contains(p.getId())))
                .toList();
        return new MisFavoritos(disponibles, todos.size() - disponibles.size());
    }

    /** Quita de una vez los favoritos que ya no se pueden ver. */
    @Transactional
    public int limpiarNoDisponibles(String correo) {
        Usuario u = usuario(correo);
        int n = 0;
        for (Favorito f : favoritos.delUsuario(u.getId())) {
            if (!visible(f.getPublicacion())) {
                n += favoritos.quitar(u.getId(), f.getPublicacion().getId());
            }
        }
        return n;
    }

    @Transactional(readOnly = true)
    public long vecesGuardada(Long publicacionId) {
        return favoritos.countByIdPublicacionId(publicacionId);
    }

    private static boolean visible(Publicacion p) {
        return p.getEstado() == EstadoPublicacion.ACTIVA || p.getEstado() == EstadoPublicacion.RESERVADA;
    }

    private Usuario usuario(String correo) {
        return usuarios.findByCorreoInstitucionalIgnoreCase(correo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
