-- SmartIA 2.0 | CATALOGO DEMO (sin cuentas ni notas)
-- Ejecutar solamente despues de 000_estructura_limpia.sql y ANTES de crear datos nuevos.
USE smartia_v2;

-- areas
INSERT INTO `areas` (`id_area`, `codigo`, `nombre`) VALUES
(1, 'MAT', 'Matematicas'),
(2, 'LECT', 'Comprension lectora');

-- actividades
INSERT INTO `actividades` (`id_actividad`, `codigo`, `id_area`, `titulo`, `descripcion`, `contenido_lectura`, `dificultad`, `grado_recomendado`, `publicada`, `creado_en`) VALUES
(1, 'ACT-MAT-001', 1, 'Fracciones basicas', 'Practica con fracciones.', NULL, 'BASICO', 1, 1, '2026-11-15 20:42:15'),
(2, 'ACT-LECT-001', 2, 'Lectura: el huerto escolar', 'Comprension de un texto breve.', 'El grupo preparo un huerto en el colegio. Primero limpio el terreno y despues sembro semillas. Cada semana los estudiantes regaron las plantas.', 'BASICO', 1, 1, '2026-11-15 20:42:15');

-- preguntas
INSERT INTO `preguntas` (`id_pregunta`, `codigo`, `id_area`, `id_actividad`, `enunciado`, `explicacion`, `dificultad`, `puntos`, `activa`) VALUES
(1, 'P-MAT-001', 1, 1, '¿Cuanto es 1/2 + 1/4?', 'Con denominador comun: 2/4 + 1/4 = 3/4.', 'BASICO', 10, 1),
(2, 'P-MAT-002', 1, 1, '¿Cuanto es 6 x 7?', 'Seis grupos de siete suman 42.', 'BASICO', 10, 1),
(3, 'P-LECT-001', 2, 2, '¿Que hicieron los estudiantes despues de limpiar el terreno?', 'El texto indica que despues sembraron semillas.', 'BASICO', 10, 1),
(4, 'P-CON-MAT-001', 1, NULL, '¿Cuánto es el 15% de 200?', NULL, 'INTERMEDIO', 10, 1),
(5, 'P-CON-MAT-002', 1, NULL, 'Completa la secuencia: 3, 6, 12, 24, ...', NULL, 'INTERMEDIO', 10, 1),
(6, 'P-CON-MAT-003', 1, NULL, '¿Cuál es el área de un rectángulo de 8 cm por 5 cm?', NULL, 'BASICO', 10, 1);

-- opciones
INSERT INTO `opciones` (`id_opcion`, `id_pregunta`, `texto`, `es_correcta`, `orden`) VALUES
(1, 1, '3/4', 1, 1),
(2, 1, '1/6', 0, 2),
(3, 1, '2/4', 0, 3),
(4, 2, '42', 1, 1),
(5, 2, '36', 0, 2),
(6, 2, '48', 0, 3),
(7, 3, 'Sembraron semillas', 1, 1),
(8, 3, 'Cosecharon frutas', 0, 2),
(9, 3, 'Pintaron paredes', 0, 3),
(10, 4, '20', 0, 1),
(11, 4, '30', 1, 2),
(12, 4, '35', 0, 3),
(13, 5, '36', 0, 1),
(14, 5, '48', 1, 2),
(15, 5, '42', 0, 3),
(16, 6, '40 cm²', 1, 1),
(17, 6, '26 cm²', 0, 2),
(18, 6, '13 cm²', 0, 3);

-- concursos
INSERT INTO `concursos` (`id_concurso`, `codigo`, `id_area`, `titulo`, `descripcion`, `duracion_minutos`, `max_intentos`, `inicia_en`, `termina_en`, `estado`, `creado_en`) VALUES
(1, 'CON-MAT-001', 1, 'Reto matematico inicial', 'Concurso de prueba con dos preguntas.', 10, 2, NULL, NULL, 'PUBLICADO', '2026-11-15 20:42:15'),
(2, 'TEST_TIEMPO_01', 1, 'Prueba de control de tiempo', 'Concurso temporal para validar el vencimiento.', 1, 1, NULL, NULL, 'PUBLICADO', '2026-11-16 00:44:45'),
(3, 'CON-MAT-003', 1, 'Desafio matematico SmartIA', 'Competencia de razonamiento y matematica.', 5, 1, NULL, NULL, 'PUBLICADO', '2026-11-16 16:26:23');

-- concurso_preguntas
INSERT INTO `concurso_preguntas` (`id_concurso`, `id_pregunta`, `orden`) VALUES
(1, 1, 1),
(1, 2, 2),
(2, 1, 1),
(2, 2, 2),
(3, 4, 1),
(3, 5, 2),
(3, 6, 3);

-- temas_academicos
INSERT INTO `temas_academicos` (`id_tema`, `id_area`, `codigo`, `nombre`, `descripcion`) VALUES
(1, 1, 'MAT_FRACCIONES', 'Fracciones', 'Operaciones y conceptos con fracciones'),
(2, 1, 'MAT_MULTIPLICACION', 'Multiplicación', 'Multiplicación de números naturales'),
(3, 1, 'MAT_PORCENTAJES', 'Porcentajes', 'Cálculos y problemas con porcentajes'),
(4, 1, 'MAT_SUCESIONES', 'Sucesiones numéricas', 'Identificación de patrones numéricos'),
(5, 1, 'MAT_GEOMETRIA', 'Geometría', 'Áreas y propiedades de figuras'),
(6, 2, 'LECT_LITERAL', 'Comprensión literal', 'Identificación de información explícita');

-- preguntas_temas
INSERT INTO `preguntas_temas` (`id_pregunta`, `id_tema`) VALUES
(1, 1),
(2, 2),
(3, 6),
(4, 3),
(5, 4),
(6, 5);

