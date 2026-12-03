-- Nuevo contador independiente. No modifica intentos, respuestas ni ranking.
-- El contador global anterior se conserva para respaldo, pero deja de utilizarse.
CREATE TABLE IF NOT EXISTS oportunidades_por_concurso (
 id_estudiante BIGINT UNSIGNED NOT NULL,
 id_concurso BIGINT UNSIGNED NOT NULL,
 usadas TINYINT UNSIGNED NOT NULL DEFAULT 0,
 desbloqueo DATETIME NULL,
 PRIMARY KEY (id_estudiante,id_concurso),
 FOREIGN KEY (id_estudiante) REFERENCES estudiantes(id_estudiante),
 FOREIGN KEY (id_concurso) REFERENCES concursos(id_concurso)
) ENGINE=InnoDB;
