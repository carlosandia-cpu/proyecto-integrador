-- Historial de IA separado de prácticas, concursos y notas oficiales.
CREATE TABLE IF NOT EXISTS kairos_practicas_ia (
 id CHAR(36) PRIMARY KEY,
 id_estudiante BIGINT UNSIGNED NOT NULL,
 id_tema BIGINT UNSIGNED NOT NULL,
 tema VARCHAR(120) NOT NULL,
 dificultad VARCHAR(15) NOT NULL,
 preguntas LONGTEXT NOT NULL,
 respuestas LONGTEXT NOT NULL,
 creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_kairos_ia_alumno_fecha (id_estudiante,creado_en),
 FOREIGN KEY (id_estudiante) REFERENCES estudiantes(id_estudiante) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
