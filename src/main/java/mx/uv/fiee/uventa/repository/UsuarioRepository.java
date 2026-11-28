package mx.uv.fiee.uventa.repository;

import java.time.Instant;
import java.util.Optional;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {
    Optional<Usuario> findByCorreoInstitucionalIgnoreCase(String correo);
    boolean existsByCorreoInstitucionalIgnoreCase(String correo);
    boolean existsByMatricula(String matricula);

    long countByActivoTrue();
    long countByFechaRegistroAfter(Instant desde);
    long countByRolAndActivoTrue(Rol rol);
}
