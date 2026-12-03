package mx.uv.fiee.uventa.service;

public class CupoAgotadoException extends RuntimeException {
    public CupoAgotadoException() {
        super("Completaste tu bloque gratuito de publicaciones. Elige una actividad en Dar y Recibir para desbloquear otro.");
    }
}
