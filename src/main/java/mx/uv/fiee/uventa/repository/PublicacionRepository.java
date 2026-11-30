package mx.uv.fiee.uventa.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import mx.uv.fiee.uventa.model.Publicacion;
import mx.uv.fiee.uventa.model.EstadoPublicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PublicacionRepository
        extends JpaRepository<Publicacion, Long>, JpaSpecificationExecutor<Publicacion> {

                /*publicaciones de un usuario, de la mas nueva a la mas antigua, sin las eliminadas */
                List<Publicacion> findByUsuarioIdAndEstadoNotOrderByFechaPublicacionDesc(Long usuarioId, EstadoPublicacion excluir);

    /** Incluye destacados heredados y solicitudes aprobadas vigentes. */
    @Query(value = "SELECT d.id_publicacion FROM destacado d "
            + "WHERE d.estado = 'ACTIVO' AND d.fecha_fin > now() "
            + "UNION SELECT p.id_publicacion FROM publicacion p WHERE p.destacada_hasta > now()",
            nativeQuery = true)
    List<Long> idsDestacadasVigentes();

    long countByUsuarioIdAndEstadoIn(Long usuarioId, Collection<EstadoPublicacion> estados);

    /** Cambia de estado todas las publicaciones de un usuario que estén en alguno de los estados dados. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Publicacion p SET p.estado = :nuevo, p.fechaActualizacion = :ahora "
            + "WHERE p.usuario.id = :u AND p.estado IN :de")
    int cambiarEstadoDeUsuario(@Param("u") Long usuarioId, @Param("de") Collection<EstadoPublicacion> de,
                               @Param("nuevo") EstadoPublicacion nuevo, @Param("ahora") Instant ahora);

    long countByCategoriaId(Long categoriaId);

    long countByOcultaPorModeracionTrue();

    long countByFechaPublicacionAfter(Instant desde);

    /** [estado, total] para las estadísticas del panel. */
    @Query("SELECT p.estado, COUNT(p) FROM Publicacion p GROUP BY p.estado")
    List<Object[]> conteoPorEstado();

    /** [categoría, total] de publicaciones en los estados dados, de la más usada a la menos usada. */
    @Query("SELECT c.nombre, COUNT(p) FROM Publicacion p JOIN p.categoria c WHERE p.estado IN :estados "
            + "GROUP BY c.nombre ORDER BY COUNT(p) DESC")
    List<Object[]> conteoPorCategoria(@Param("estados") Collection<EstadoPublicacion> estados);
}
