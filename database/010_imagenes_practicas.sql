-- Migración aditiva: no altera preguntas, intentos ni notas existentes.
CREATE TABLE IF NOT EXISTS imagenes_practica_pregunta (
 id_pregunta BIGINT UNSIGNED PRIMARY KEY,
 tipo_mime VARCHAR(20) NOT NULL,
 contenido MEDIUMBLOB NOT NULL,
 CONSTRAINT fk_ipp_pregunta FOREIGN KEY (id_pregunta) REFERENCES preguntas(id_pregunta) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS imagenes_practica_lectura (
 id_actividad BIGINT UNSIGNED PRIMARY KEY,
 tipo_mime VARCHAR(20) NOT NULL,
 contenido MEDIUMBLOB NOT NULL,
 CONSTRAINT fk_ipl_actividad FOREIGN KEY (id_actividad) REFERENCES actividades(id_actividad) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
