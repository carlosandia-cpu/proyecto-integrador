# Diagnostico de backend e IA de SmartIA

Herramientas de mantenimiento independientes del codigo de produccion. No alteran tablas, credenciales, rutas ni la interfaz. Ejecutar desde la raiz del repositorio con Python 3 y Git. En Windows, sustituir `python` por `py -3` si corresponde.

## Configuracion y base de datos

```powershell
python tools/smartia_backend/config_check.py
python tools/smartia_backend/db_check.py --inventory-only
python tools/smartia_backend/db_check.py --host 127.0.0.1 --port 3306
```

El inventario SQL identifica archivos y huellas para comparar cambios. La comprobacion TCP no valida el esquema ni las credenciales. Verificar manualmente los valores de entorno y los puertos efectivos de Spring Boot y Django; el README puede corresponder a otra version.

## Rutas y API

```powershell
python tools/smartia_backend/routes.py
```

El inventario muestra declaraciones y ubicaciones. Revisar los prefijos de clase y las rutas incluidas antes de elegir las comprobaciones HTTP. Con el servidor iniciado, ajustar la URL y el estado esperado a la configuracion actual. Ejemplo para una ruta publica, solo si existe y esta documentada como publica:

```powershell
python tools/smartia_backend/smoke.py --base http://127.0.0.1:8080 --case /api/concursos=200
```

Para una ruta protegida sin sesion, elegir el estado previsto por la configuracion real (401 o 403, por ejemplo). No enviar solicitudes de escritura. Los estados HTTP no certifican por si solos la correccion de los datos ni de los permisos de todos los roles.

## Gemini / KAIROS

```powershell
python tools/smartia_backend/gemini_check.py
```

Comprueba referencias a `GEMINI_API_KEY` y presencia de la variable, sin mostrarla ni llamar a Google. No guardar claves en Git. La validez de la clave y las respuestas educativas se comprueban por separado en la aplicacion.

## Pruebas de las herramientas

```powershell
python -m unittest discover -s tools/smartia_backend -p 'test_*.py' -v
```

Las pruebas usan datos sinteticos y un servidor HTTP local de prueba. No representan pruebas de aceptacion de SmartIA. Registrar por separado los resultados obtenidos con los servidores reales.
