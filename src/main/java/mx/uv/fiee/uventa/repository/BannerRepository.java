package mx.uv.fiee.uventa.repository;

import java.time.LocalDate;
import java.util.List;
import mx.uv.fiee.uventa.model.Banner;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BannerRepository extends JpaRepository<Banner, Long> {
    List<Banner> findByActivoTrueAndFechaInicioLessThanEqualAndFechaFinGreaterThanEqualOrderByOrdenAsc(
            LocalDate fechaInicio, LocalDate fechaFin);

    List<Banner> findAllByOrderByOrdenAscFechaCreacionDesc();
}
