# Evidencias de verificación

Aplicación ensayada en una base aislada con cuentas de demostración.

## Compilación Java y JUnit

- [INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
- [INFO] BUILD SUCCESS

## Compilación web

- ✓ built in 431ms

## Compilación Android

- BUILD SUCCESSFUL in 2m 44s

## Firma de APK

- Verifies
- Verified using v2 scheme (APK Signature Scheme v2): true

## Recorridos web y API

- OK Sesión web administrativa y verificación CSRF
- OK Cuentas y organización escolar con administración Django; dos roles denegados
- OK WEB-01 y WEB-02 matrícula pendiente, aprobación y rechazo de acceso ajeno
- OK HU-01/02 seis prácticas; lectura de 300 s, avance anticipado, aciertos y aprobación
- OK HU-03/09 refuerzo por diagnóstico, solución e historial cronológico
- OK WEB-03/04/05 formulario, lectura previa, penalización idempotente y nota 10/20
- OK WEB-06 historial del docente: 7 resultados, páginas 5 + 2 y filtro oficial
- OK WEB-07/08 diagnóstico, propiedad y borrado de chat; error controlado sin clave Gemini
- OK HU-04–07 concursos: 60/30 s, penalización, tres inicios, bloqueo 24 h y renovación con reloj de BD adelantado en el ensayo
- OK Vencimiento de pregunta en servidor y retiro de una evaluación sin perder la entrega
- OK PNG de evaluación: subida desde Django, recuperación por docente y aislamiento de otro alumno
- OK Chromium: acceso de tres roles, recarga de sesión, navegación del historial y capturas de datos de ensayo

## Emulador Android API 26

- Success
- Pantalla de acceso nativa comprobada
- OK MOB-01 ingreso de estudiante a Spring Boot real
- OK MOB-01 Android completó la práctica de tres preguntas y recibió el resultado del servidor
- OK Rotación mantuvo el resultado

## Instalación del paquete precompilado

- 000_estructura_limpia OK
- 000_catalogo_demo OK
- 001_organizacion_escolar OK
- 002_kairos_historial OK
- 003_evaluaciones_docentes OK
- 004_formularios_docentes OK
- 005_continuidad OK
- Base independiente smartia_expo lista.
- Se reutiliza smartia_expo. Tus cuentas, matrículas y resultados se conservan.
- OK JAR final y React precompilado servidos desde smartia_expo

## Alcance

La prueba WEB-05 verificó la penalización y el efecto de un aviso duplicado en la API. La detección de una salida depende del evento que comunique el navegador. La renovación de 24 horas y el vencimiento de pregunta se comprobaron desplazando el vencimiento en MariaDB de ensayo. MOB-01 corresponde al emulador Android 8.0 con Spring y MariaDB reales. El script Windows se revisó y se ejecutaron en Linux las operaciones equivalentes de instalación del paquete. Quedan por confirmar el arranque en la PC Windows del equipo, el teléfono físico, accesibilidad con lector de pantalla y una consulta real de Gemini con texto y foto. El equipo conserva el historial real de sprints y commits.
