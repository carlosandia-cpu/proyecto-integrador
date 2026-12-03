-- SmartIA 2.0 | ESTRUCTURA VACIA PARA ENTORNO NUEVO
-- No contiene usuarios, contrasenas, historiales ni respuestas personales.
-- NO ejecutar sobre una base de datos con datos que se quieran conservar.
CREATE DATABASE IF NOT EXISTS smartia_v2 CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE smartia_v2;

-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Servidor: 127.0.0.1
-- Tiempo de generación: 24-11-2026 a las 19:50:56
-- Versión del servidor: 10.4.32-MariaDB
-- Versión de PHP: 8.2.12

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Base de datos: `smartia_v2`
--

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `actividades`
--

CREATE TABLE `actividades` (
  `id_actividad` bigint(20) UNSIGNED NOT NULL,
  `codigo` varchar(30) NOT NULL,
  `id_area` smallint(5) UNSIGNED NOT NULL,
  `titulo` varchar(180) NOT NULL,
  `descripcion` text DEFAULT NULL,
  `contenido_lectura` text DEFAULT NULL,
  `dificultad` enum('BASICO','INTERMEDIO','AVANZADO') NOT NULL DEFAULT 'BASICO',
  `grado_recomendado` tinyint(3) UNSIGNED DEFAULT NULL,
  `publicada` tinyint(1) NOT NULL DEFAULT 0,
  `creado_en` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `actividades`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `areas`
--

CREATE TABLE `areas` (
  `id_area` smallint(5) UNSIGNED NOT NULL,
  `codigo` varchar(20) NOT NULL,
  `nombre` varchar(80) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `areas`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `concursos`
--

CREATE TABLE `concursos` (
  `id_concurso` bigint(20) UNSIGNED NOT NULL,
  `codigo` varchar(30) NOT NULL,
  `id_area` smallint(5) UNSIGNED DEFAULT NULL,
  `titulo` varchar(180) NOT NULL,
  `descripcion` text DEFAULT NULL,
  `duracion_minutos` smallint(5) UNSIGNED NOT NULL DEFAULT 15,
  `max_intentos` tinyint(3) UNSIGNED NOT NULL DEFAULT 1,
  `inicia_en` datetime DEFAULT NULL,
  `termina_en` datetime DEFAULT NULL,
  `estado` enum('BORRADOR','PUBLICADO','CERRADO') NOT NULL DEFAULT 'BORRADOR',
  `creado_en` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `concursos`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `concurso_preguntas`
--

CREATE TABLE `concurso_preguntas` (
  `id_concurso` bigint(20) UNSIGNED NOT NULL,
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `orden` smallint(5) UNSIGNED NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `concurso_preguntas`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `control_preguntas_actividad`
--

CREATE TABLE `control_preguntas_actividad` (
  `id_control` bigint(20) UNSIGNED NOT NULL,
  `id_intento_actividad` bigint(20) UNSIGNED NOT NULL,
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `inicio_en` datetime(3) NOT NULL DEFAULT current_timestamp(3),
  `duracion_segundos` int(11) NOT NULL,
  `estado` varchar(20) NOT NULL DEFAULT 'ACTIVA',
  `fin_en` datetime(3) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `control_preguntas_actividad`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `control_preguntas_concurso`
--

CREATE TABLE `control_preguntas_concurso` (
  `id_control` bigint(20) UNSIGNED NOT NULL,
  `id_intento` bigint(20) UNSIGNED NOT NULL,
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `inicio_en` datetime(3) NOT NULL DEFAULT current_timestamp(3),
  `duracion_segundos` int(10) UNSIGNED NOT NULL,
  `estado` enum('ACTIVA','RESPONDIDA','VENCIDA','PENALIZADA') NOT NULL DEFAULT 'ACTIVA',
  `motivo_penalizacion` varchar(50) DEFAULT NULL,
  `fin_en` datetime(3) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `control_preguntas_concurso`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `docentes`
--

CREATE TABLE `docentes` (
  `id_docente` bigint(20) UNSIGNED NOT NULL,
  `id_usuario` bigint(20) UNSIGNED NOT NULL,
  `especialidad` varchar(100) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `docentes`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `docente_estudiante`
--

CREATE TABLE `docente_estudiante` (
  `id_docente` bigint(20) UNSIGNED NOT NULL,
  `id_estudiante` bigint(20) UNSIGNED NOT NULL,
  `asignado_en` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `docente_estudiante`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `estudiantes`
--

CREATE TABLE `estudiantes` (
  `id_estudiante` bigint(20) UNSIGNED NOT NULL,
  `id_usuario` bigint(20) UNSIGNED NOT NULL,
  `grado` tinyint(3) UNSIGNED NOT NULL,
  `seccion` varchar(12) DEFAULT NULL,
  `fecha_registro` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `estudiantes`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `intentos_actividad`
--

CREATE TABLE `intentos_actividad` (
  `id_intento_actividad` bigint(20) UNSIGNED NOT NULL,
  `id_estudiante` bigint(20) UNSIGNED NOT NULL,
  `id_actividad` bigint(20) UNSIGNED NOT NULL,
  `inicio_en` datetime NOT NULL DEFAULT current_timestamp(),
  `fin_en` datetime DEFAULT NULL,
  `estado` enum('EN_CURSO','FINALIZADO') NOT NULL DEFAULT 'EN_CURSO',
  `puntaje_obtenido` decimal(8,2) NOT NULL DEFAULT 0.00,
  `lectura_finalizada_en` datetime DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `intentos_actividad`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `intentos_concurso`
--

CREATE TABLE `intentos_concurso` (
  `id_intento` bigint(20) UNSIGNED NOT NULL,
  `id_estudiante` bigint(20) UNSIGNED NOT NULL,
  `id_concurso` bigint(20) UNSIGNED NOT NULL,
  `numero_intento` tinyint(3) UNSIGNED NOT NULL,
  `inicio_en` datetime NOT NULL DEFAULT current_timestamp(),
  `fin_en` datetime DEFAULT NULL,
  `estado` enum('EN_CURSO','FINALIZADO','ANULADO') NOT NULL DEFAULT 'EN_CURSO',
  `puntaje_obtenido` decimal(8,2) NOT NULL DEFAULT 0.00
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `intentos_concurso`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `opciones`
--

CREATE TABLE `opciones` (
  `id_opcion` bigint(20) UNSIGNED NOT NULL,
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `texto` varchar(600) NOT NULL,
  `es_correcta` tinyint(1) NOT NULL DEFAULT 0,
  `orden` tinyint(3) UNSIGNED NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `opciones`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `preguntas`
--

CREATE TABLE `preguntas` (
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `codigo` varchar(30) NOT NULL,
  `id_area` smallint(5) UNSIGNED NOT NULL,
  `id_actividad` bigint(20) UNSIGNED DEFAULT NULL,
  `enunciado` text NOT NULL,
  `explicacion` text DEFAULT NULL,
  `dificultad` enum('BASICO','INTERMEDIO','AVANZADO') NOT NULL DEFAULT 'BASICO',
  `puntos` smallint(5) UNSIGNED NOT NULL DEFAULT 10,
  `activa` tinyint(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `preguntas`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `preguntas_temas`
--

CREATE TABLE `preguntas_temas` (
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `id_tema` bigint(20) UNSIGNED NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `preguntas_temas`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `progreso_estudiante`
--

CREATE TABLE `progreso_estudiante` (
  `id_progreso` bigint(20) UNSIGNED NOT NULL,
  `id_estudiante` bigint(20) UNSIGNED NOT NULL,
  `id_area` smallint(5) UNSIGNED NOT NULL,
  `actividades_completadas` int(10) UNSIGNED NOT NULL DEFAULT 0,
  `promedio_puntaje` decimal(6,2) NOT NULL DEFAULT 0.00,
  `actualizado_en` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `recomendaciones_ia`
--

CREATE TABLE `recomendaciones_ia` (
  `id_recomendacion` bigint(20) UNSIGNED NOT NULL,
  `id_estudiante` bigint(20) UNSIGNED NOT NULL,
  `id_area` smallint(5) UNSIGNED DEFAULT NULL,
  `id_intento_concurso` bigint(20) UNSIGNED DEFAULT NULL,
  `id_intento_actividad` bigint(20) UNSIGNED DEFAULT NULL,
  `proveedor` varchar(60) NOT NULL DEFAULT 'Gemini',
  `modelo` varchar(100) DEFAULT NULL,
  `contenido` text NOT NULL,
  `creado_en` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `respuestas_actividad`
--

CREATE TABLE `respuestas_actividad` (
  `id_respuesta_actividad` bigint(20) UNSIGNED NOT NULL,
  `id_intento_actividad` bigint(20) UNSIGNED NOT NULL,
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `id_opcion` bigint(20) UNSIGNED NOT NULL,
  `respondida_en` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `respuestas_actividad`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `respuestas_concurso`
--

CREATE TABLE `respuestas_concurso` (
  `id_respuesta` bigint(20) UNSIGNED NOT NULL,
  `id_intento` bigint(20) UNSIGNED NOT NULL,
  `id_pregunta` bigint(20) UNSIGNED NOT NULL,
  `id_opcion` bigint(20) UNSIGNED NOT NULL,
  `respondida_en` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `respuestas_concurso`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `temas_academicos`
--

CREATE TABLE `temas_academicos` (
  `id_tema` bigint(20) UNSIGNED NOT NULL,
  `id_area` smallint(5) UNSIGNED NOT NULL,
  `codigo` varchar(40) NOT NULL,
  `nombre` varchar(120) NOT NULL,
  `descripcion` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `temas_academicos`
--


-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `usuarios`
--

CREATE TABLE `usuarios` (
  `id_usuario` bigint(20) UNSIGNED NOT NULL,
  `nombre` varchar(100) NOT NULL,
  `apellidos` varchar(120) NOT NULL,
  `correo` varchar(180) NOT NULL,
  `hash_password` varchar(255) NOT NULL,
  `rol` enum('ESTUDIANTE','DOCENTE','ADMIN') NOT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT 1,
  `creado_en` timestamp NOT NULL DEFAULT current_timestamp(),
  `actualizado_en` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `usuarios`
--


--
-- Índices para tablas volcadas
--

--
-- Indices de la tabla `actividades`
--
ALTER TABLE `actividades`
  ADD PRIMARY KEY (`id_actividad`),
  ADD UNIQUE KEY `codigo` (`codigo`),
  ADD KEY `fk_actividad_area` (`id_area`);

--
-- Indices de la tabla `areas`
--
ALTER TABLE `areas`
  ADD PRIMARY KEY (`id_area`),
  ADD UNIQUE KEY `codigo` (`codigo`);

--
-- Indices de la tabla `concursos`
--
ALTER TABLE `concursos`
  ADD PRIMARY KEY (`id_concurso`),
  ADD UNIQUE KEY `codigo` (`codigo`),
  ADD KEY `fk_concurso_area` (`id_area`);

--
-- Indices de la tabla `concurso_preguntas`
--
ALTER TABLE `concurso_preguntas`
  ADD PRIMARY KEY (`id_concurso`,`id_pregunta`),
  ADD UNIQUE KEY `uq_concurso_orden` (`id_concurso`,`orden`),
  ADD KEY `fk_cp_pregunta` (`id_pregunta`);

--
-- Indices de la tabla `control_preguntas_actividad`
--
ALTER TABLE `control_preguntas_actividad`
  ADD PRIMARY KEY (`id_control`),
  ADD UNIQUE KEY `uq_control_intento_pregunta` (`id_intento_actividad`,`id_pregunta`),
  ADD KEY `fk_control_pregunta` (`id_pregunta`);

--
-- Indices de la tabla `control_preguntas_concurso`
--
ALTER TABLE `control_preguntas_concurso`
  ADD PRIMARY KEY (`id_control`),
  ADD UNIQUE KEY `uq_control_concurso_pregunta` (`id_intento`,`id_pregunta`),
  ADD KEY `fk_control_concurso_pregunta` (`id_pregunta`);

--
-- Indices de la tabla `docentes`
--
ALTER TABLE `docentes`
  ADD PRIMARY KEY (`id_docente`),
  ADD UNIQUE KEY `id_usuario` (`id_usuario`);

--
-- Indices de la tabla `docente_estudiante`
--
ALTER TABLE `docente_estudiante`
  ADD PRIMARY KEY (`id_docente`,`id_estudiante`),
  ADD KEY `fk_de_estudiante` (`id_estudiante`);

--
-- Indices de la tabla `estudiantes`
--
ALTER TABLE `estudiantes`
  ADD PRIMARY KEY (`id_estudiante`),
  ADD UNIQUE KEY `id_usuario` (`id_usuario`);

--
-- Indices de la tabla `intentos_actividad`
--
ALTER TABLE `intentos_actividad`
  ADD PRIMARY KEY (`id_intento_actividad`),
  ADD KEY `fk_ia_estudiante` (`id_estudiante`),
  ADD KEY `fk_ia_actividad` (`id_actividad`);

--
-- Indices de la tabla `intentos_concurso`
--
ALTER TABLE `intentos_concurso`
  ADD PRIMARY KEY (`id_intento`),
  ADD UNIQUE KEY `uq_intento_estudiante_concurso` (`id_estudiante`,`id_concurso`,`numero_intento`),
  ADD KEY `fk_ic_concurso` (`id_concurso`);

--
-- Indices de la tabla `opciones`
--
ALTER TABLE `opciones`
  ADD PRIMARY KEY (`id_opcion`),
  ADD UNIQUE KEY `uq_opcion_orden` (`id_pregunta`,`orden`),
  ADD UNIQUE KEY `uq_opcion_pregunta` (`id_opcion`,`id_pregunta`);

--
-- Indices de la tabla `preguntas`
--
ALTER TABLE `preguntas`
  ADD PRIMARY KEY (`id_pregunta`),
  ADD UNIQUE KEY `codigo` (`codigo`),
  ADD KEY `fk_pregunta_area` (`id_area`),
  ADD KEY `fk_pregunta_actividad` (`id_actividad`);

--
-- Indices de la tabla `preguntas_temas`
--
ALTER TABLE `preguntas_temas`
  ADD PRIMARY KEY (`id_pregunta`,`id_tema`),
  ADD KEY `fk_pt_tema` (`id_tema`);

--
-- Indices de la tabla `progreso_estudiante`
--
ALTER TABLE `progreso_estudiante`
  ADD PRIMARY KEY (`id_progreso`),
  ADD UNIQUE KEY `uq_progreso_estudiante_area` (`id_estudiante`,`id_area`),
  ADD KEY `fk_progreso_area` (`id_area`);

--
-- Indices de la tabla `recomendaciones_ia`
--
ALTER TABLE `recomendaciones_ia`
  ADD PRIMARY KEY (`id_recomendacion`),
  ADD KEY `fk_ri_estudiante` (`id_estudiante`),
  ADD KEY `fk_ri_area` (`id_area`),
  ADD KEY `fk_ri_concurso` (`id_intento_concurso`),
  ADD KEY `fk_ri_actividad` (`id_intento_actividad`);

--
-- Indices de la tabla `respuestas_actividad`
--
ALTER TABLE `respuestas_actividad`
  ADD PRIMARY KEY (`id_respuesta_actividad`),
  ADD UNIQUE KEY `uq_respuesta_actividad` (`id_intento_actividad`,`id_pregunta`),
  ADD KEY `fk_ra_pregunta` (`id_pregunta`),
  ADD KEY `fk_ra_opcion_pregunta` (`id_opcion`,`id_pregunta`);

--
-- Indices de la tabla `respuestas_concurso`
--
ALTER TABLE `respuestas_concurso`
  ADD PRIMARY KEY (`id_respuesta`),
  ADD UNIQUE KEY `uq_respuesta_concurso` (`id_intento`,`id_pregunta`),
  ADD KEY `fk_rc_pregunta` (`id_pregunta`),
  ADD KEY `fk_rc_opcion_pregunta` (`id_opcion`,`id_pregunta`);

--
-- Indices de la tabla `temas_academicos`
--
ALTER TABLE `temas_academicos`
  ADD PRIMARY KEY (`id_tema`),
  ADD UNIQUE KEY `codigo` (`codigo`),
  ADD KEY `fk_tema_area` (`id_area`);

--
-- Indices de la tabla `usuarios`
--
ALTER TABLE `usuarios`
  ADD PRIMARY KEY (`id_usuario`),
  ADD UNIQUE KEY `correo` (`correo`);

--
-- AUTO_INCREMENT de las tablas volcadas
--

--
-- AUTO_INCREMENT de la tabla `actividades`
--
ALTER TABLE `actividades`
  MODIFY `id_actividad` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=3;

--
-- AUTO_INCREMENT de la tabla `areas`
--
ALTER TABLE `areas`
  MODIFY `id_area` smallint(5) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=3;

--
-- AUTO_INCREMENT de la tabla `concursos`
--
ALTER TABLE `concursos`
  MODIFY `id_concurso` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=4;

--
-- AUTO_INCREMENT de la tabla `control_preguntas_actividad`
--
ALTER TABLE `control_preguntas_actividad`
  MODIFY `id_control` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=21;

--
-- AUTO_INCREMENT de la tabla `control_preguntas_concurso`
--
ALTER TABLE `control_preguntas_concurso`
  MODIFY `id_control` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=8;

--
-- AUTO_INCREMENT de la tabla `docentes`
--
ALTER TABLE `docentes`
  MODIFY `id_docente` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=2;

--
-- AUTO_INCREMENT de la tabla `estudiantes`
--
ALTER TABLE `estudiantes`
  MODIFY `id_estudiante` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=3;

--
-- AUTO_INCREMENT de la tabla `intentos_actividad`
--
ALTER TABLE `intentos_actividad`
  MODIFY `id_intento_actividad` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=27;

--
-- AUTO_INCREMENT de la tabla `intentos_concurso`
--
ALTER TABLE `intentos_concurso`
  MODIFY `id_intento` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=15;

--
-- AUTO_INCREMENT de la tabla `opciones`
--
ALTER TABLE `opciones`
  MODIFY `id_opcion` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=19;

--
-- AUTO_INCREMENT de la tabla `preguntas`
--
ALTER TABLE `preguntas`
  MODIFY `id_pregunta` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=7;

--
-- AUTO_INCREMENT de la tabla `progreso_estudiante`
--
ALTER TABLE `progreso_estudiante`
  MODIFY `id_progreso` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT de la tabla `recomendaciones_ia`
--
ALTER TABLE `recomendaciones_ia`
  MODIFY `id_recomendacion` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT de la tabla `respuestas_actividad`
--
ALTER TABLE `respuestas_actividad`
  MODIFY `id_respuesta_actividad` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=29;

--
-- AUTO_INCREMENT de la tabla `respuestas_concurso`
--
ALTER TABLE `respuestas_concurso`
  MODIFY `id_respuesta` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=14;

--
-- AUTO_INCREMENT de la tabla `temas_academicos`
--
ALTER TABLE `temas_academicos`
  MODIFY `id_tema` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=7;

--
-- AUTO_INCREMENT de la tabla `usuarios`
--
ALTER TABLE `usuarios`
  MODIFY `id_usuario` bigint(20) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=4;

--
-- Restricciones para tablas volcadas
--

--
-- Filtros para la tabla `actividades`
--
ALTER TABLE `actividades`
  ADD CONSTRAINT `fk_actividad_area` FOREIGN KEY (`id_area`) REFERENCES `areas` (`id_area`);

--
-- Filtros para la tabla `concursos`
--
ALTER TABLE `concursos`
  ADD CONSTRAINT `fk_concurso_area` FOREIGN KEY (`id_area`) REFERENCES `areas` (`id_area`);

--
-- Filtros para la tabla `concurso_preguntas`
--
ALTER TABLE `concurso_preguntas`
  ADD CONSTRAINT `fk_cp_concurso` FOREIGN KEY (`id_concurso`) REFERENCES `concursos` (`id_concurso`),
  ADD CONSTRAINT `fk_cp_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`);

--
-- Filtros para la tabla `control_preguntas_actividad`
--
ALTER TABLE `control_preguntas_actividad`
  ADD CONSTRAINT `fk_control_intento` FOREIGN KEY (`id_intento_actividad`) REFERENCES `intentos_actividad` (`id_intento_actividad`),
  ADD CONSTRAINT `fk_control_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`);

--
-- Filtros para la tabla `control_preguntas_concurso`
--
ALTER TABLE `control_preguntas_concurso`
  ADD CONSTRAINT `fk_control_concurso_intento` FOREIGN KEY (`id_intento`) REFERENCES `intentos_concurso` (`id_intento`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_control_concurso_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`);

--
-- Filtros para la tabla `docentes`
--
ALTER TABLE `docentes`
  ADD CONSTRAINT `fk_docente_usuario` FOREIGN KEY (`id_usuario`) REFERENCES `usuarios` (`id_usuario`);

--
-- Filtros para la tabla `docente_estudiante`
--
ALTER TABLE `docente_estudiante`
  ADD CONSTRAINT `fk_de_docente` FOREIGN KEY (`id_docente`) REFERENCES `docentes` (`id_docente`),
  ADD CONSTRAINT `fk_de_estudiante` FOREIGN KEY (`id_estudiante`) REFERENCES `estudiantes` (`id_estudiante`);

--
-- Filtros para la tabla `estudiantes`
--
ALTER TABLE `estudiantes`
  ADD CONSTRAINT `fk_estudiante_usuario` FOREIGN KEY (`id_usuario`) REFERENCES `usuarios` (`id_usuario`);

--
-- Filtros para la tabla `intentos_actividad`
--
ALTER TABLE `intentos_actividad`
  ADD CONSTRAINT `fk_ia_actividad` FOREIGN KEY (`id_actividad`) REFERENCES `actividades` (`id_actividad`),
  ADD CONSTRAINT `fk_ia_estudiante` FOREIGN KEY (`id_estudiante`) REFERENCES `estudiantes` (`id_estudiante`);

--
-- Filtros para la tabla `intentos_concurso`
--
ALTER TABLE `intentos_concurso`
  ADD CONSTRAINT `fk_ic_concurso` FOREIGN KEY (`id_concurso`) REFERENCES `concursos` (`id_concurso`),
  ADD CONSTRAINT `fk_ic_estudiante` FOREIGN KEY (`id_estudiante`) REFERENCES `estudiantes` (`id_estudiante`);

--
-- Filtros para la tabla `opciones`
--
ALTER TABLE `opciones`
  ADD CONSTRAINT `fk_opcion_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`) ON DELETE CASCADE;

--
-- Filtros para la tabla `preguntas`
--
ALTER TABLE `preguntas`
  ADD CONSTRAINT `fk_pregunta_actividad` FOREIGN KEY (`id_actividad`) REFERENCES `actividades` (`id_actividad`) ON DELETE SET NULL,
  ADD CONSTRAINT `fk_pregunta_area` FOREIGN KEY (`id_area`) REFERENCES `areas` (`id_area`);

--
-- Filtros para la tabla `preguntas_temas`
--
ALTER TABLE `preguntas_temas`
  ADD CONSTRAINT `fk_pt_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`),
  ADD CONSTRAINT `fk_pt_tema` FOREIGN KEY (`id_tema`) REFERENCES `temas_academicos` (`id_tema`);

--
-- Filtros para la tabla `progreso_estudiante`
--
ALTER TABLE `progreso_estudiante`
  ADD CONSTRAINT `fk_progreso_area` FOREIGN KEY (`id_area`) REFERENCES `areas` (`id_area`),
  ADD CONSTRAINT `fk_progreso_estudiante` FOREIGN KEY (`id_estudiante`) REFERENCES `estudiantes` (`id_estudiante`);

--
-- Filtros para la tabla `recomendaciones_ia`
--
ALTER TABLE `recomendaciones_ia`
  ADD CONSTRAINT `fk_ri_actividad` FOREIGN KEY (`id_intento_actividad`) REFERENCES `intentos_actividad` (`id_intento_actividad`),
  ADD CONSTRAINT `fk_ri_area` FOREIGN KEY (`id_area`) REFERENCES `areas` (`id_area`),
  ADD CONSTRAINT `fk_ri_concurso` FOREIGN KEY (`id_intento_concurso`) REFERENCES `intentos_concurso` (`id_intento`),
  ADD CONSTRAINT `fk_ri_estudiante` FOREIGN KEY (`id_estudiante`) REFERENCES `estudiantes` (`id_estudiante`);

--
-- Filtros para la tabla `respuestas_actividad`
--
ALTER TABLE `respuestas_actividad`
  ADD CONSTRAINT `fk_ra_intento` FOREIGN KEY (`id_intento_actividad`) REFERENCES `intentos_actividad` (`id_intento_actividad`),
  ADD CONSTRAINT `fk_ra_opcion_pregunta` FOREIGN KEY (`id_opcion`,`id_pregunta`) REFERENCES `opciones` (`id_opcion`, `id_pregunta`),
  ADD CONSTRAINT `fk_ra_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`);

--
-- Filtros para la tabla `respuestas_concurso`
--
ALTER TABLE `respuestas_concurso`
  ADD CONSTRAINT `fk_rc_intento` FOREIGN KEY (`id_intento`) REFERENCES `intentos_concurso` (`id_intento`),
  ADD CONSTRAINT `fk_rc_opcion_pregunta` FOREIGN KEY (`id_opcion`,`id_pregunta`) REFERENCES `opciones` (`id_opcion`, `id_pregunta`),
  ADD CONSTRAINT `fk_rc_pregunta` FOREIGN KEY (`id_pregunta`) REFERENCES `preguntas` (`id_pregunta`);

--
-- Filtros para la tabla `temas_academicos`
--
ALTER TABLE `temas_academicos`
  ADD CONSTRAINT `fk_tema_area` FOREIGN KEY (`id_area`) REFERENCES `areas` (`id_area`);
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
