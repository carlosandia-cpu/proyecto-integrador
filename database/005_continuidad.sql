USE smartia_v2;
CREATE TABLE IF NOT EXISTS oportunidades_concurso (
 id_estudiante BIGINT UNSIGNED PRIMARY KEY,
 usadas TINYINT UNSIGNED NOT NULL DEFAULT 0,
 desbloqueo DATETIME NULL,
 FOREIGN KEY (id_estudiante) REFERENCES estudiantes(id_estudiante)
) ENGINE=InnoDB;
ALTER TABLE intentos_concurso MODIFY numero_intento INT UNSIGNED NOT NULL;
UPDATE concursos SET max_intentos=3 WHERE max_intentos<>3;
ALTER TABLE evaluaciones_docente ADD COLUMN IF NOT EXISTS accion_vencimiento VARCHAR(12) NOT NULL DEFAULT 'AVANZAR',
 ADD COLUMN IF NOT EXISTS segundos_lectura INT NULL;
CREATE TABLE IF NOT EXISTS refuerzos (
 id_refuerzo BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
 id_estudiante BIGINT UNSIGNED NOT NULL, id_pregunta BIGINT UNSIGNED NOT NULL,
 objetivo VARCHAR(180) NOT NULL, id_opcion BIGINT UNSIGNED NULL, creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (id_estudiante) REFERENCES estudiantes(id_estudiante),
 FOREIGN KEY (id_pregunta) REFERENCES preguntas(id_pregunta),
 FOREIGN KEY (id_opcion) REFERENCES opciones(id_opcion)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS turnos_kairos (
 id_conversacion BIGINT UNSIGNED NOT NULL, solicitud CHAR(36) NOT NULL, respuesta MEDIUMTEXT NOT NULL,
 PRIMARY KEY(id_conversacion,solicitud), FOREIGN KEY(id_conversacion) REFERENCES conversaciones_kairos(id_conversacion) ON DELETE CASCADE
) ENGINE=InnoDB;
-- Concurso de lectura con el texto y las opciones del catálogo del equipo.
INSERT IGNORE INTO concursos(codigo,id_area,titulo,descripcion,duracion_minutos,max_intentos,estado)
 SELECT 'CON-LECT-HUERTO',a.id_area,'Lectura del huerto escolar',act.contenido_lectura,5,3,'PUBLICADO'
 FROM actividades act JOIN areas a USING(id_area) WHERE act.codigo='ACT-LECT-001';
INSERT IGNORE INTO concurso_preguntas(id_concurso,id_pregunta,orden)
 SELECT c.id_concurso,p.id_pregunta,1 FROM concursos c JOIN preguntas p ON p.codigo='P-LECT-001' WHERE c.codigo='CON-LECT-HUERTO';
-- Ítems adicionales de demostración a partir del texto del huerto y de los temas del catálogo.
INSERT IGNORE INTO preguntas(codigo,id_area,id_actividad,enunciado,explicacion,puntos,activa)
 SELECT 'LECT-HUERTO-RIEGO',id_area,id_actividad,'¿Con qué frecuencia regaron las plantas?','La última oración dice que los estudiantes regaron las plantas cada semana.',10,1 FROM actividades WHERE codigo='ACT-LECT-001';
INSERT IGNORE INTO preguntas(codigo,id_area,id_actividad,enunciado,explicacion,puntos,activa)
 SELECT 'MAT-FRAC-EQUIV',id_area,id_actividad,'¿Qué fracción equivale a tres cuartos?','Al multiplicar por dos el numerador y el denominador de 3/4 se obtiene 6/8.',10,1 FROM actividades WHERE codigo='ACT-MAT-001';
INSERT IGNORE INTO opciones(id_pregunta,texto,es_correcta,orden)
 SELECT p.id_pregunta,x.texto,x.correcta,x.orden FROM preguntas p JOIN
 (SELECT 'LECT-HUERTO-RIEGO' codigo,'Cada semana' texto,1 correcta,1 orden UNION ALL SELECT 'LECT-HUERTO-RIEGO','Cada mes',0,2 UNION ALL SELECT 'LECT-HUERTO-RIEGO','Solo al sembrar',0,3 UNION ALL SELECT 'MAT-FRAC-EQUIV','6/8',1,1 UNION ALL SELECT 'MAT-FRAC-EQUIV','3/8',0,2 UNION ALL SELECT 'MAT-FRAC-EQUIV','6/4',0,3) x ON x.codigo=p.codigo;
INSERT IGNORE INTO preguntas_temas(id_pregunta,id_tema)
 SELECT p.id_pregunta,t.id_tema FROM preguntas p JOIN temas_academicos t ON
 (p.codigo='LECT-HUERTO-RIEGO' AND t.codigo='LECT_LITERAL') OR (p.codigo='MAT-FRAC-EQUIV' AND t.codigo='MAT_FRACCIONES');
