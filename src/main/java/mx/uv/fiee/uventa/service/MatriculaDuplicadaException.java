package mx.uv.fiee.uventa.service;

public class MatriculaDuplicadaException extends RuntimeException {

    public MatriculaDuplicadaException() {
        super("La matrícula ya está asociada a otra cuenta.");
    }
}
