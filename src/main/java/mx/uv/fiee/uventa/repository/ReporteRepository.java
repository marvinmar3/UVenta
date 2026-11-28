package mx.uv.fiee.uventa.repository;

import java.time.Instant;
import java.util.List;
import mx.uv.fiee.uventa.model.Reporte;
import mx.uv.fiee.uventa.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReporteRepository extends JpaRepository<Reporte, Long> {
    /** Evita que la misma persona reporte varias veces lo mismo mientras siga abierto. */
    boolean existsByReportanteIdAndPublicacionIdAndEstado(Long reportanteId, Long publicacionId, String estado);

    long countByEstado(String estado);

    long countByPublicacionIdAndEstado(Long publicacionId, String estado);

    /** Reportes en un estado, con publicación, vendedor y reportante ya cargados (más recientes primero). */
    @Query("SELECT r FROM Reporte r JOIN FETCH r.publicacion p JOIN FETCH p.usuario JOIN FETCH r.reportante "
            + "LEFT JOIN FETCH r.admin WHERE r.estado = :estado ORDER BY r.fecha DESC")
    List<Reporte> conDetalle(@Param("estado") String estado);

    /** Cierra de una vez todos los reportes abiertos de una publicación. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Reporte r SET r.estado = :nuevo, r.admin = :admin, r.resolucion = :resolucion, "
            + "r.fechaResolucion = :ahora WHERE r.publicacion.id = :p AND r.estado = 'ABIERTO'")
    int cerrarAbiertosDe(@Param("p") Long publicacionId, @Param("nuevo") String nuevo, @Param("admin") Usuario admin,
                         @Param("resolucion") String resolucion, @Param("ahora") Instant ahora);

    /** [idPublicacion, reportes abiertos] para marcar las publicaciones con reportes pendientes. */
    @Query("SELECT r.publicacion.id, COUNT(r) FROM Reporte r WHERE r.estado = 'ABIERTO' GROUP BY r.publicacion.id")
    List<Object[]> abiertosPorPublicacion();
}
