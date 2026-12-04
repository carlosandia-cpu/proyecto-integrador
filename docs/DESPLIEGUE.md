# Guía de despliegue — SmartIA 2.0

## 1. Alcance

El arranque local en Windows se ha utilizado para la demostración del proyecto. Esta guía documenta también una propuesta de instalación en un servidor Linux con HTTPS. El despliegue de producción no se ha validado de extremo a extremo; requiere adaptar y probar la configuración antes de publicar el sistema.

## 2. Requisitos del servidor

- Linux (por ejemplo Ubuntu Server), Git, JDK 21, Maven, Python 3.10 o superior y venv, Node.js y npm compatibles con Vite, MariaDB y Nginx.
- Un dominio y certificado TLS válido para acceso público.
- Acceso a Internet desde los backends para Gemini.
- Una cuenta de servicio sin privilegios de administrador del sistema, espacio para datos, registros y copias de seguridad.

Arquitectura de red: navegador y Android → HTTPS/443 → Nginx → Django/8000 → Spring Boot/8081 cuando corresponda. Django y Spring Boot consultan MariaDB/3306; ambos pueden solicitar servicios de Gemini. Mantener 8000, 8081 y 3306 internos, sin exponerlos a Internet.

## 3. Obtener y preparar el código

Desde una cuenta de servicio, en un directorio autorizado:

```bash
git clone https://github.com/carlosandia-cpu/proyecto-integrador.git
cd proyecto-integrador
```

Si el repositorio es privado, utilizar el método de autenticación autorizado por GitHub. Verificar la rama y el commit de entrega. Revisar que `pom.xml` comience con la declaración XML sin líneas vacías previas.

```bash
cd frontend/usuario-web
npm ci
npm run build
cd ../..
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r backend/administracion-django/requirements.txt
```

El frontend compilado se encuentra en `frontend/usuario-web/dist`. Django entrega los recursos compilados; conservar la estructura del repositorio.

## 4. Base de datos

Iniciar MariaDB como servicio del sistema. Crear una base `smartia_expo` con la estructura y migraciones de `database/`. Para una instalación nueva se puede utilizar `scripts/preparar_demo.py`, que crea la base de demostración y aplica las migraciones. Utilizar temporalmente una cuenta autorizada para ejecutar DDL; no reutilizar una cuenta root para la ejecución ordinaria. En una instalación existente, realizar una copia de seguridad y revisar el estado de migraciones antes de ejecutar el script.

Variables de entorno necesarias (valores ilustrativos, no son credenciales):

```bash
export DB_HOST=127.0.0.1
export DB_PORT=3306
export DB_NAME=smartia_expo
export DB_USER='<usuario-autorizado>'
read -rs -p 'Clave MariaDB: ' DB_PASSWORD; echo
export DB_PASSWORD
export SPRING_DATASOURCE_URL="jdbc:mariadb://${DB_HOST}:${DB_PORT}/${DB_NAME}"
python scripts/preparar_demo.py
```

Antes del arranque normal, configurar una cuenta de aplicación con permisos limitados a su base y los permisos que exijan las operaciones verificadas. Retirar las credenciales temporales de instalación. No utilizar datos ni cuentas de demostración en un servicio público.

## 5. Configuración de los servicios

Mantener los secretos en variables de entorno o en archivos de configuración del gestor de servicios con permisos restringidos (fuera del repositorio).

| Variable | Propósito |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Dirección y nombre de la base |
| `DB_USER`, `DB_PASSWORD` | Credenciales de MariaDB |
| `SPRING_DATASOURCE_URL` | URL JDBC de Spring Boot; debe apuntar a la misma base |
| `SPRING_PORT` | Puerto al que Django reenvía peticiones Java (8081) |
| `DJANGO_SECRET_KEY` | Clave persistente de Django, privada y aleatoria |
| `SMARTIA_HTTPS` | Valor `1` al publicar con HTTPS |
| `GEMINI_API_KEY` | Clave privada para KAIROS |
| `SMARTIA_BOOTSTRAP_ADMIN_ENABLED` | Desactivar después de crear el administrador inicial |

Si se necesita un administrador inicial, utilizar el mecanismo de bootstrap previsto por el proyecto y las variables `SMARTIA_ADMIN_EMAIL` y `SMARTIA_ADMIN_PASSWORD` de forma temporal; desactivarlo tras verificar la cuenta. Nunca incluir contraseñas o claves reales en Git.

## 6. Spring Boot

Desde la raíz, con las variables de entorno configuradas:

```bash
cd backend/usuario-springboot
mvn clean package
java -jar target/usuario-springboot-0.0.1-SNAPSHOT.jar --server.address=127.0.0.1 --server.port=8081
```

Si el nombre del JAR cambia, usar el artefacto generado por Maven. El puerto predeterminado del proyecto se define en `src/main/resources/application.properties`. Hibernate valida el esquema; debe estar preparado previamente. Para operación continua, configurar un servicio systemd con usuario no privilegiado, directorio de trabajo, entorno privado y reinicio controlado.

## 7. Django y proxy HTTPS

El arranque local usa `manage.py runserver`, que no es apropiado para producción. Antes de publicar, revisar `backend/administracion-django/settings.py`: configurar `ALLOWED_HOSTS` con el dominio real, `CSRF_TRUSTED_ORIGINS` con su origen HTTPS cuando proceda, una clave secreta persistente y cookies seguras. Si Nginx termina TLS, configurar `SECURE_PROXY_SSL_HEADER` únicamente cuando el proxy confiable sobrescriba ese encabezado. Sustituir la caché de sesión local por un backend compartido adecuado antes de utilizar varios procesos. Revisar también el manejo de adjuntos, tamaños máximos, registros y datos persistentes.

Como adaptación propuesta, instalar Gunicorn en el entorno virtual y crear `backend/administracion-django/wsgi.py` si el proyecto aún no contiene una entrada WSGI:

```python
import os
from django.core.wsgi import get_wsgi_application
os.environ.setdefault('DJANGO_SETTINGS_MODULE', 'settings')
application = get_wsgi_application()
```

```bash
# Desde la raíz, con el entorno virtual activado
python -m pip install gunicorn
cd backend/administracion-django
python -m django check --settings=settings
python -m django check --deploy --settings=settings
gunicorn --bind 127.0.0.1:8000 --workers 1 --threads 4 --timeout 240 wsgi:application
```

El ejemplo usa un proceso para evitar fragmentar la caché local durante pruebas; para producción configurar y comprobar un backend de sesiones compartido y ajustar la concurrencia. Registrar y fijar las dependencias de producción una vez verificadas. Crear otro servicio systemd para Django, con dependencia operativa de MariaDB y Spring Boot.

Configurar Nginx para aceptar HTTPS en el dominio real, con certificado válido y redirección de HTTP a HTTPS. En el bloque HTTPS, el proxy hacia Django puede partir de:

```nginx
location / {
    proxy_pass http://127.0.0.1:8000;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_read_timeout 240s;
    client_max_body_size 5m;
}
```

Este fragmento no es una configuración completa de TLS. Validar el archivo de Nginx, las políticas CSRF y los límites de carga antes de recargar el servicio. Abrir únicamente los puertos públicos necesarios (HTTPS/443 y, si se requiere, HTTP/80 para redirección o validación del certificado); restringir el acceso administrativo.

## 8. Android

Abrir `mobile/smartia-android` en Android Studio. Para conectarse al servidor publicado, configurar la URL HTTPS de Django, por ejemplo `https://smartia.example.com` (dominio ilustrativo). `10.0.2.2` solo corresponde al host del emulador local, no al servidor remoto. Verificar certificados, cookies y permisos de red; no desactivar la validación TLS. Generar y probar el APK correspondiente.

## 9. Verificación y mantenimiento

- Comprobar el inicio de MariaDB, Spring Boot y Django, y revisar los logs.
- Verificar desde el servidor `http://127.0.0.1:8081/api/areas` y `http://127.0.0.1:8000/` (según permisos y configuración).
- Verificar HTTPS y acceso web desde otro dispositivo, sin publicar puertos internos.
- Probar inicio/cierre de sesión y acceso autorizado por rol con cuentas de prueba.
- Publicar una evaluación como docente desde la web y responderla desde Android; comprobar el resultado en ambas plataformas.
- Probar KAIROS con una clave válida, validar el manejo de errores y comprobar que sus prácticas no alteren notas oficiales.
- Revisar adjuntos, permisos, sesiones, logs sin secretos, copias de seguridad y restauración.
- Registrar versión desplegada, resultados, errores y cambios de configuración. No declarar el despliegue terminado hasta comprobar los casos anteriores.

Para actualizar, respaldar la base, obtener los cambios autorizados, revisar migraciones, recompilar React y Java, instalar dependencias actualizadas y reiniciar los servicios de manera controlada.

## 10. Alternativa local verificada

En Windows, iniciar MariaDB mediante XAMPP y ejecutar `Iniciar_SmartIA.cmd` desde la raíz. El script automatiza el build, las dependencias y la preparación de `smartia_expo`, y levanta los servicios. Acceder desde `http://localhost:8000` o desde el emulador con `http://10.0.2.2:8000`. Esta modalidad es adecuada para una demostración local, no para exposición pública en Internet.
