# SmartIA 2.0

Plataforma educativa web y Android desarrollada como proyecto integrador de Diseño y Desarrollo de Software en TECSUP. Busca fortalecer el aprendizaje de matemáticas y comprensión lectora mediante actividades, evaluaciones, concursos y seguimiento académico.

## Funcionalidades

- **Administrador:** gestión de colegios, secciones, docentes, estudiantes y contenido educativo.
- **Docente:** gestión de matrículas, publicación de evaluaciones y consulta de resultados.
- **Estudiante:** prácticas, concursos, evaluaciones oficiales, perfil académico y tutor KAIROS.
- **KAIROS:** tutor educativo y prácticas de refuerzo mediante la API de Gemini. Las prácticas IA no alteran las notas oficiales ni la clasificación de concursos.

## Arquitectura

```mermaid
flowchart TD
    W[Web: React y Vite] -->|Fetch| D[Django: 8000]
    A[Android: Kotlin y Compose] -->|Retrofit y OkHttp| D
    D -->|HTTP REST| S[Spring Boot: 8081]
    D -->|PyMySQL| B[(MariaDB: 3306)]
    S -->|JPA y JDBC| B
    D -->|Practicas IA| G[Gemini API]
    S -->|Tutor KAIROS| G
```

## Tecnologías

| Módulo | Herramientas |
|---|---|
| Web | React, Vite, JavaScript, Fetch |
| Android | Kotlin, Jetpack Compose, Retrofit, OkHttp, Coroutines |
| Backend | Django, Python, Spring Boot, Java 21, Maven |
| Persistencia | MariaDB, PyMySQL, Spring Data JPA, Hibernate, JDBC |
| IA | Gemini API |
| Gestión | Scrum, Git y GitHub |

## Estructura

```text
backend/administracion-django/  # Sesiones, rutas, gestión y servicios IA
backend/usuario-springboot/    # API REST y lógica de negocio
frontend/usuario-web/         # Aplicación React
mobile/smartia-android/       # Aplicación móvil
database/                    # SQL y migraciones
scripts/                     # Preparación y ejecución
pruebas/                     # Evidencias y pruebas
docs/                        # Documentación
Iniciar_SmartIA.cmd           # Arranque local en Windows
Iniciar_SmartIA.ps1           # Script de automatización
```

## Ejecución local en Windows

### Requisitos

- Java JDK 21 y Maven (o Maven Wrapper incluido en el proyecto).
- Python compatible con Django 5.2 (3.10 o superior).
- Node.js y npm compatibles con la versión de Vite del proyecto.
- MariaDB, por ejemplo mediante XAMPP.
- Android Studio y un emulador para ejecutar el cliente móvil.
- Conexión a Internet y clave Gemini para las funciones de IA.

### Inicio rápido

```powershell
git clone https://github.com/carlosandia-cpu/proyecto-integrador.git
cd proyecto-integrador
```

1. Iniciar MySQL/MariaDB en XAMPP.
2. Ejecutar desde la raíz del proyecto:

```powershell
.\Iniciar_SmartIA.cmd
```

3. Introducir las credenciales de MariaDB y, si corresponde, las del administrador inicial y la clave Gemini solicitadas por el script. No guardar secretos en Git.
4. Abrir <http://localhost:8000>. Mantener la terminal abierta.
5. Para Android, abrir `mobile/smartia-android` en Android Studio y ejecutar la aplicación. Configurar `http://10.0.2.2:8000` como servidor cuando se use el emulador oficial en la misma PC.

| Servicio | Puerto local |
|---|---:|
| Django | 8000 |
| Spring Boot | 8081 |
| MariaDB | 3306 |
| Vite (desarrollo, opcional) | 5173 |

El script prepara la base `smartia_expo` y aplica migraciones. Respaldar los datos antes de actualizar una instalación existente. No es necesario iniciar los backends por separado si el script está en ejecución.

## Despliegue en servidor

Consultar la [guía de despliegue](docs/DESPLIEGUE.md), que distingue el arranque local probado del procedimiento propuesto para un servidor con HTTPS.

## Demostración

[Video de demostración de SmartIA 2.0](https://drive.google.com/file/d/1gE105UAtt_GWN-mO41mYQ6qyGDflRHmn/view?usp=sharing)

## Equipo

- Carlos Nicolas Andia Tejada
- Noe Oswaldo Escobal
- Ivan Rodrigo Jara Ayala

TECSUP — Proyecto integrador, 2026.
