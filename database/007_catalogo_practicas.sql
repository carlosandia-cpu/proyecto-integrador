-- Conserva preguntas, IDs, intentos y resultados. Corrige el nombre del catálogo demo mixto.
UPDATE actividades a
SET a.titulo = 'Operaciones básicas',
    a.descripcion = 'Practica fracciones y multiplicación.'
WHERE a.codigo = 'ACT-MAT-001'
  AND a.titulo = 'Fracciones basicas'
  AND EXISTS (SELECT 1 FROM preguntas p WHERE p.id_actividad = a.id_actividad AND p.codigo = 'P-MAT-002');
