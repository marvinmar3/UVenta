package mx.uv.fiee.uventa.repository;

import java.time.Instant;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {
    Optional<Usuario> findByCorreoInstitucionalIgnoreCase(String correo);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where lower(u.correoInstitucional) = lower(:correo)")
    Optional<Usuario> findByCorreoInstitucionalIgnoreCaseForUpdate(@Param("correo") String correo);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> findByIdForUpdate(@Param("id") Long id);
    boolean existsByCorreoInstitucionalIgnoreCase(String correo);
    boolean existsByMatricula(String matricula);

    long countByActivoTrue();
    long countByFechaRegistroAfter(Instant desde);
    long countByRolAndActivoTrue(Rol rol);
}
