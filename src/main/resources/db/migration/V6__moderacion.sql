-- V6: moderación desde el panel de administración.
-- Una publicación oculta por un administrador no aparece en el catálogo
-- y su dueño no puede reactivarla.
ALTER TABLE publicacion
    ADD COLUMN oculta_por_moderacion BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN motivo_moderacion VARCHAR(200);

-- Quién atendió cada reporte, cuándo y qué se decidió.
ALTER TABLE reporte
    ADD COLUMN id_admin BIGINT REFERENCES usuario(id_usuario) ON DELETE SET NULL,
    ADD COLUMN resolucion VARCHAR(200),
    ADD COLUMN fecha_resolucion TIMESTAMPTZ;
