package mx.uv.fiee.uventa.repository;

import java.util.List;
import mx.uv.fiee.uventa.model.EstadoSolicitudDestacado;
import mx.uv.fiee.uventa.model.SolicitudDestacado;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface SolicitudDestacadoRepository extends JpaRepository<SolicitudDestacado, Long> {
    boolean existsByPublicacion_IdAndEstado(Long publicacionId, EstadoSolicitudDestacado estado);
    boolean existsByReferencia(String referencia);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SolicitudDestacado s WHERE s.id = :id")
    java.util.Optional<SolicitudDestacado> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"publicacion", "usuario"})
    List<SolicitudDestacado> findAllByEstadoOrderByFechaSolicitudAsc(EstadoSolicitudDestacado estado);

    @EntityGraph(attributePaths = {"publicacion", "usuario"})
    List<SolicitudDestacado> findAllByOrderByFechaSolicitudDesc();

    @Query("SELECT s.publicacion.id FROM SolicitudDestacado s "
            + "WHERE LOWER(s.usuario.correoInstitucional) = LOWER(:correo) AND s.estado = :estado")
    List<Long> idsPorUsuarioYEstado(@Param("correo") String correo,
                                    @Param("estado") EstadoSolicitudDestacado estado);
}
