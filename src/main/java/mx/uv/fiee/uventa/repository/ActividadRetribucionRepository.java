package mx.uv.fiee.uventa.repository;

import java.util.List;
import mx.uv.fiee.uventa.model.ActividadRetribucion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActividadRetribucionRepository extends JpaRepository<ActividadRetribucion, Long> {
    List<ActividadRetribucion> findByActivaTrueOrderByEjeAscTituloAsc();
    List<ActividadRetribucion> findAllByOrderByEjeAscTituloAsc();
}
