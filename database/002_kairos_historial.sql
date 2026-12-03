-- SmartIA 2.0 | Migracion 002 | Historial privado con borrado real
USE smartia_v2;
CREATE TABLE IF NOT EXISTS conversaciones_kairos (
 id_conversacion BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 id_estudiante BIGINT UNSIGNED NOT NULL,
 titulo VARCHAR(100) NOT NULL DEFAULT 'Nueva conversación',
 creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 actualizada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 KEY idx_kairos_alumno_fecha(id_estudiante,actualizada_en),
 CONSTRAINT fk_kairos_estudiante FOREIGN KEY(id_estudiante) REFERENCES estudiantes(id_estudiante)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS mensajes_kairos (
 id_mensaje BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 id_conversacion BIGINT UNSIGNED NOT NULL,
 rol ENUM('usuario','kairos') NOT NULL,
 texto MEDIUMTEXT NOT NULL,
 creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY idx_mensajes_chat(id_conversacion,id_mensaje),
 CONSTRAINT fk_mensaje_kairos FOREIGN KEY(id_conversacion)
 REFERENCES conversaciones_kairos(id_conversacion) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
