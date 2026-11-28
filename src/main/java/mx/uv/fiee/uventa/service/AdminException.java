package mx.uv.fiee.uventa.service;

/** Acción de moderación que no se puede realizar (se muestra como aviso, no como error 500). */
public class AdminException extends RuntimeException {
    public AdminException(String mensaje) {
        super(mensaje);
    }
}
