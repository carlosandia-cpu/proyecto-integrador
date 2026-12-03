-- SmartIA 2.0 | Migracion 004 | Formularios docentes
-- IMPORTANTE: ejecutar solamente una vez, tras 001, 002 y 003; conservar respaldo SQL.
USE smartia_v2;

ALTER TABLE evaluaciones_docente
  ADD COLUMN IF NOT EXISTS modo_formulario TINYINT(1) NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS duracion_minutos SMALLINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS tiempo_pregunta_segundos SMALLINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS restriccion_salida ENUM('NINGUNA','PENALIZAR','FINALIZAR') NOT NULL DEFAULT 'NINGUNA',
  ADD COLUMN IF NOT EXISTS lectura TEXT NULL,
  ADD COLUMN IF NOT EXISTS imagen_lectura_id BIGINT UNSIGNED NULL;

CREATE TABLE IF NOT EXISTS imagenes_evaluacion (
  id_imagen BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_docente BIGINT UNSIGNED NOT NULL,
  tipo_mime VARCHAR(40) NOT NULL,
  contenido MEDIUMBLOB NOT NULL,
  creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_imge_docente FOREIGN KEY(id_docente) REFERENCES docentes(id_docente)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS imagenes_preguntas_evaluacion (
  id_pregunta BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  id_imagen BIGINT UNSIGNED NOT NULL,
  CONSTRAINT fk_ipe_pregunta FOREIGN KEY(id_pregunta) REFERENCES preguntas(id_pregunta),
  CONSTRAINT fk_ipe_imagen FOREIGN KEY(id_imagen) REFERENCES imagenes_evaluacion(id_imagen)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sesiones_evaluacion (
  id_sesion BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_evaluacion BIGINT UNSIGNED NOT NULL,
  id_estudiante BIGINT UNSIGNED NOT NULL,
  etapa ENUM('LECTURA','PREGUNTAS','FINALIZADA') NOT NULL,
  indice_pregunta SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  iniciado_en DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  vence_en DATETIME(3) NULL,
  pregunta_iniciada_en DATETIME(3) NULL,
  finalizada_en DATETIME(3) NULL,
  UNIQUE KEY uq_sesion_alumno(id_evaluacion,id_estudiante),
  CONSTRAINT fk_se_eval FOREIGN KEY(id_evaluacion) REFERENCES evaluaciones_docente(id_evaluacion),
  CONSTRAINT fk_se_est FOREIGN KEY(id_estudiante) REFERENCES estudiantes(id_estudiante)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS respuestas_sesion_evaluacion (
  id_sesion BIGINT UNSIGNED NOT NULL,
  id_pregunta BIGINT UNSIGNED NOT NULL,
  id_opcion BIGINT UNSIGNED NULL,
  estado ENUM('RESPONDIDA','OMITIDA','VENCIDA','PENALIZADA') NOT NULL,
  puntos_obtenidos SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY(id_sesion,id_pregunta),
  CONSTRAINT fk_rse_sesion FOREIGN KEY(id_sesion) REFERENCES sesiones_evaluacion(id_sesion),
  CONSTRAINT fk_rse_pregunta FOREIGN KEY(id_pregunta) REFERENCES preguntas(id_pregunta),
  CONSTRAINT fk_rse_opcion FOREIGN KEY(id_opcion) REFERENCES opciones(id_opcion)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
