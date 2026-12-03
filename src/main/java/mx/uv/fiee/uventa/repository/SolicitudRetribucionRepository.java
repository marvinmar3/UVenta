package mx.uv.fiee.uventa.repository;

import java.util.List;
import java.util.Optional;
import mx.uv.fiee.uventa.model.EstadoSolicitudRetribucion;
import mx.uv.fiee.uventa.model.SolicitudRetribucion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SolicitudRetribucionRepository extends JpaRepository<SolicitudRetribucion, Long> {
    Optional<SolicitudRetribucion> findFirstByUsuarioIdOrderByFechaCreacionDesc(Long usuarioId);

    Optional<SolicitudRetribucion> findFirstByUsuarioIdAndEstadoInOrderByFechaCreacionDesc(
            Long usuarioId, List<EstadoSolicitudRetribucion> estados);

    List<SolicitudRetribucion> findByEstadoOrderByFechaCreacionAsc(EstadoSolicitudRetribucion estado);

    long countByEstado(EstadoSolicitudRetribucion estado);

    boolean existsByFolio(String folio);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SolicitudRetribucion s where s.id = :id")
    Optional<SolicitudRetribucion> findByIdForUpdate(@Param("id") Long id);
}
