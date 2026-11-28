package mx.uv.fiee.uventa.service;

/** Error de negocio asociado a un campo de los formularios de "Mi cuenta". */
public class CuentaException extends RuntimeException {
    private final String campo;

    public CuentaException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
