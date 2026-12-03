-- SmartIA 2.0 | Migracion 001 | MariaDB 10.4+
-- Ejecutar UNA VEZ sobre smartia_v2 despues de exportar un respaldo.
-- Nunca borra ni modifica evaluaciones o cuentas existentes.
-- NO incorpora cuentas ni contrasenas predeterminadas.
USE smartia_v2;

CREATE TABLE IF NOT EXISTS instituciones (
  id_institucion BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(24) NOT NULL UNIQUE,
  nombre VARCHAR(180) NOT NULL,
  activo TINYINT(1) NOT NULL DEFAULT 1,
  creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS secciones_escolares (
  id_seccion BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_institucion BIGINT UNSIGNED NOT NULL,
  nivel ENUM('PRIMARIA','SECUNDARIA') NOT NULL,
  grado TINYINT UNSIGNED NOT NULL,
  letra VARCHAR(10) NOT NULL,
  anio SMALLINT UNSIGNED NOT NULL,
  codigo_invitacion VARCHAR(16) NOT NULL UNIQUE,
  activo TINYINT(1) NOT NULL DEFAULT 1,
  creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_seccion_institucion FOREIGN KEY (id_institucion) REFERENCES instituciones(id_institucion),
  CONSTRAINT uq_seccion_escolar UNIQUE (id_institucion,nivel,grado,letra,anio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- areas sirve como catalogo inicial de materias (MAT y LECT).
CREATE TABLE IF NOT EXISTS docente_seccion_materia (
  id_docente BIGINT UNSIGNED NOT NULL,
  id_seccion BIGINT UNSIGNED NOT NULL,
  id_area SMALLINT UNSIGNED NOT NULL,
  asignado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(id_docente,id_seccion,id_area),
  CONSTRAINT fk_dsm_docente FOREIGN KEY (id_docente) REFERENCES docentes(id_docente),
  CONSTRAINT fk_dsm_seccion FOREIGN KEY (id_seccion) REFERENCES secciones_escolares(id_seccion),
  CONSTRAINT fk_dsm_area FOREIGN KEY (id_area) REFERENCES areas(id_area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS solicitudes_matricula (
  id_solicitud BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_seccion BIGINT UNSIGNED NOT NULL,
  id_estudiante BIGINT UNSIGNED NOT NULL,
  estado ENUM('PENDIENTE','APROBADA','RECHAZADA') NOT NULL DEFAULT 'PENDIENTE',
  solicitada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  resuelta_en TIMESTAMP NULL DEFAULT NULL,
  resuelta_por BIGINT UNSIGNED NULL,
  UNIQUE KEY uq_solicitud_seccion_estudiante(id_seccion,id_estudiante),
  KEY idx_solicitudes_seccion_estado(id_seccion,estado),
  CONSTRAINT fk_sm_seccion FOREIGN KEY (id_seccion) REFERENCES secciones_escolares(id_seccion),
  CONSTRAINT fk_sm_estudiante FOREIGN KEY (id_estudiante) REFERENCES estudiantes(id_estudiante),
  CONSTRAINT fk_sm_resolutor FOREIGN KEY (resuelta_por) REFERENCES docentes(id_docente)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS matriculas (
  id_matricula BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_seccion BIGINT UNSIGNED NOT NULL,
  id_estudiante BIGINT UNSIGNED NOT NULL,
  activa TINYINT(1) NOT NULL DEFAULT 1,
  aprobada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_matricula_seccion_estudiante(id_seccion,id_estudiante),
  KEY idx_matriculas_estudiante(id_estudiante,activa),
  CONSTRAINT fk_matricula_seccion FOREIGN KEY (id_seccion) REFERENCES secciones_escolares(id_seccion),
  CONSTRAINT fk_matricula_estudiante FOREIGN KEY (id_estudiante) REFERENCES estudiantes(id_estudiante)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
