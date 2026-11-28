package mx.uv.fiee.uventa.repository;

import java.util.List;
import mx.uv.fiee.uventa.model.Favorito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavoritoRepository extends JpaRepository<Favorito, Favorito.Llave> {

    /** Guarda sin fallar si ya existía (dos clics rápidos o dos pestañas no crean duplicados). */
    @Modifying
    @Query(value = "INSERT INTO favorito (id_usuario, id_publicacion) VALUES (:u, :p) "
            + "ON CONFLICT (id_usuario, id_publicacion) DO NOTHING", nativeQuery = true)
    int agregar(@Param("u") Long usuarioId, @Param("p") Long publicacionId);

    @Modifying
    @Query("DELETE FROM Favorito f WHERE f.id.usuarioId = :u AND f.id.publicacionId = :p")
    int quitar(@Param("u") Long usuarioId, @Param("p") Long publicacionId);

    /** Ids guardados por el usuario, para pintar los corazones del catálogo. */
    @Query("SELECT f.id.publicacionId FROM Favorito f WHERE f.id.usuarioId = :u")
    List<Long> idsDe(@Param("u") Long usuarioId);

    /** Favoritos del usuario con su publicación, del más reciente al más antiguo. */
    @Query("SELECT f FROM Favorito f JOIN FETCH f.publicacion p JOIN FETCH p.usuario JOIN FETCH p.categoria "
            + "WHERE f.id.usuarioId = :u ORDER BY f.fecha DESC")
    List<Favorito> delUsuario(@Param("u") Long usuarioId);

    /** Cuántas personas guardaron una publicación (se muestra al dueño). */
    long countByIdPublicacionId(Long publicacionId);

    long countByIdUsuarioId(Long usuarioId);
}
