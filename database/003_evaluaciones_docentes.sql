-- SmartIA 2.0 | Migracion 003 | Evaluaciones oficiales, separadas de Kairos
USE smartia_v2;
CREATE TABLE IF NOT EXISTS evaluaciones_docente (
  id_evaluacion BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_docente BIGINT UNSIGNED NOT NULL,
  id_seccion BIGINT UNSIGNED NOT NULL,
  id_area SMALLINT UNSIGNED NOT NULL,
  titulo VARCHAR(180) NOT NULL,
  instrucciones TEXT NULL,
  publicada TINYINT(1) NOT NULL DEFAULT 1,
  creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_eval_docente FOREIGN KEY(id_docente) REFERENCES docentes(id_docente),
  CONSTRAINT fk_eval_seccion FOREIGN KEY(id_seccion) REFERENCES secciones_escolares(id_seccion),
  CONSTRAINT fk_eval_area FOREIGN KEY(id_area) REFERENCES areas(id_area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS evaluacion_preguntas (
  id_evaluacion BIGINT UNSIGNED NOT NULL,
  id_pregunta BIGINT UNSIGNED NOT NULL,
  orden SMALLINT UNSIGNED NOT NULL,
  PRIMARY KEY(id_evaluacion,id_pregunta),
  CONSTRAINT fk_ep_evaluacion FOREIGN KEY(id_evaluacion) REFERENCES evaluaciones_docente(id_evaluacion),
  CONSTRAINT fk_ep_pregunta FOREIGN KEY(id_pregunta) REFERENCES preguntas(id_pregunta)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS intentos_evaluacion (
  id_intento BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_evaluacion BIGINT UNSIGNED NOT NULL,
  id_estudiante BIGINT UNSIGNED NOT NULL,
  puntaje_obtenido DECIMAL(10,2) NOT NULL,
  puntaje_maximo DECIMAL(10,2) NOT NULL,
  finalizada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_eval_estudiante(id_evaluacion,id_estudiante),
  CONSTRAINT fk_ie_eval FOREIGN KEY(id_evaluacion) REFERENCES evaluaciones_docente(id_evaluacion),
  CONSTRAINT fk_ie_est FOREIGN KEY(id_estudiante) REFERENCES estudiantes(id_estudiante)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS respuestas_evaluacion (
  id_intento BIGINT UNSIGNED NOT NULL,
  id_pregunta BIGINT UNSIGNED NOT NULL,
  id_opcion BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY(id_intento,id_pregunta),
  CONSTRAINT fk_re_intento FOREIGN KEY(id_intento) REFERENCES intentos_evaluacion(id_intento),
  CONSTRAINT fk_re_pregunta FOREIGN KEY(id_pregunta) REFERENCES preguntas(id_pregunta),
  CONSTRAINT fk_re_opcion FOREIGN KEY(id_opcion) REFERENCES opciones(id_opcion)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
