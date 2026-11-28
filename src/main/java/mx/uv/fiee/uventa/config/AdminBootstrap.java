package mx.uv.fiee.uventa.config;

import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import mx.uv.fiee.uventa.model.Rol;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Da el rol ADMIN a los correos de la propiedad {@code uventa.admin.correos} (separados por coma)
 * al arrancar. Así existe al menos un administrador sin tocar la base de datos a mano;
 * después, desde el panel se pueden nombrar más.
 */
@Component
@Slf4j
public class AdminBootstrap implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final List<String> correos;

    public AdminBootstrap(UsuarioRepository usuarios, @Value("${uventa.admin.correos:}") String correos) {
        this.usuarios = usuarios;
        this.correos = Arrays.stream(correos.split(",")).map(String::trim).filter(c -> !c.isEmpty()).toList();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String correo : correos) {
            usuarios.findByCorreoInstitucionalIgnoreCase(correo).ifPresentOrElse(u -> {
                if (u.getRol() != Rol.ADMIN) {
                    u.setRol(Rol.ADMIN);
                    usuarios.save(u);
                    log.info("{} ahora es administrador de UVenta.", correo);
                }
            }, () -> log.warn("uventa.admin.correos: no existe la cuenta {} (regístrala primero).", correo));
        }
    }
}
