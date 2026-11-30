ALTER TABLE usuario
    DROP CONSTRAINT chk_usuario_datos_academicos;

ALTER TABLE usuario
    ADD CONSTRAINT chk_usuario_datos_academicos CHECK (
        (tipo_usuario = 'ESTUDIANTE' AND anio_egreso IS NULL)
        OR
        (tipo_usuario = 'EGRESADO' AND (anio_egreso IS NULL OR anio_egreso > 0))
        OR
        (tipo_usuario = 'PERSONAL' AND matricula IS NULL AND anio_egreso IS NULL)
    );
