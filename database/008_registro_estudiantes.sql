-- El registro independiente no implica matrícula ni grado escolar.
-- No modifica las cuentas o resultados existentes.
ALTER TABLE estudiantes MODIFY COLUMN grado TINYINT UNSIGNED NULL DEFAULT NULL;
