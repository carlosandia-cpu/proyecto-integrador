"""Imágenes de prácticas generales. No contiene datos de respuestas."""
import base64
import binascii
import io
import os
import warnings
from PIL import Image, UnidentifiedImageError
import pymysql
from django.http import HttpResponse, JsonResponse

MAX_IMAGEN = 2 * 1024 * 1024
MAX_TOTAL = 3 * 1024 * 1024
FORMATOS = {'PNG': 'image/png', 'JPEG': 'image/jpeg'}


def validar_imagen(valor):
    if valor is None or valor == '':
        return None
    if not isinstance(valor, str) or len(valor) > 4 * ((MAX_IMAGEN + 2) // 3) + 32:
        raise ValueError('Cada imagen debe pesar hasta 2 MB.')
    try:
        prefijo, datos = valor.split(',', 1)
        if prefijo not in ('data:image/png;base64', 'data:image/jpeg;base64'):
            raise ValueError('Usa imágenes PNG o JPEG.')
        contenido = base64.b64decode(datos, validate=True)
        if not 0 < len(contenido) <= MAX_IMAGEN:
            raise ValueError('Cada imagen debe pesar hasta 2 MB.')
        with warnings.catch_warnings():
            warnings.simplefilter('error', Image.DecompressionBombWarning)
            with Image.open(io.BytesIO(contenido)) as img:
                mime = FORMATOS.get(img.format)
                if not mime or prefijo != 'data:' + mime + ';base64':
                    raise ValueError('El contenido no coincide con un PNG o JPEG válido.')
                if max(img.size) > 4096 or img.width * img.height > 12_000_000 or getattr(img, 'n_frames', 1) != 1:
                    raise ValueError('Usa una imagen estática de hasta 4096 px por lado y 12 megapíxeles.')
                img.verify()
            with Image.open(io.BytesIO(contenido)) as img:
                img.load()
        return mime, contenido
    except (binascii.Error, UnidentifiedImageError, OSError, SyntaxError, Image.DecompressionBombError, Image.DecompressionBombWarning) as exc:
        raise ValueError('La imagen está dañada o no es válida.') from exc


def obtener_imagen(tipo, ident, admin=False):
    if tipo == 'pregunta':
        sql = '''SELECT i.tipo_mime,i.contenido FROM imagenes_practica_pregunta i
                 JOIN preguntas p USING(id_pregunta) JOIN actividades a USING(id_actividad)
                 WHERE i.id_pregunta=%s AND p.activa=1'''
    elif tipo == 'concurso':
        sql = '''SELECT i.tipo_mime,i.contenido FROM imagenes_practica_pregunta i
                 JOIN preguntas p USING(id_pregunta) WHERE i.id_pregunta=%s AND p.activa=1
                 AND EXISTS(SELECT 1 FROM concurso_preguntas cp JOIN concursos co USING(id_concurso)
                 WHERE cp.id_pregunta=p.id_pregunta AND co.estado IN ('PUBLICADO','CERRADO'))'''
    elif tipo == 'lectura':
        sql = '''SELECT i.tipo_mime,i.contenido FROM imagenes_practica_lectura i
                 JOIN actividades a USING(id_actividad) WHERE i.id_actividad=%s'''
    else:
        return HttpResponse(status=404)
    if not admin and tipo != "concurso":
        sql += ' AND a.publicada=1'
    try:
        with pymysql.connect(host=os.getenv('DB_HOST','127.0.0.1'), port=int(os.getenv('DB_PORT','3306')),
                             user=os.environ['DB_USER'], password=os.getenv('DB_PASSWORD',''),
                             database=os.getenv('DB_NAME','smartia_v2'), charset='utf8mb4',
                             cursorclass=pymysql.cursors.DictCursor) as db:
            with db.cursor() as c:
                c.execute(sql, (ident,))
                fila = c.fetchone()
    except pymysql.MySQLError:
        return JsonResponse({'mensaje':'No se pudo consultar la imagen.'}, status=503)
    if not fila:
        return HttpResponse(status=204)
    if fila['tipo_mime'] not in FORMATOS.values():
        return HttpResponse(status=404)
    r = HttpResponse(fila['contenido'], content_type=fila['tipo_mime'])
    r['Cache-Control'] = 'private, no-store'
    r['X-Content-Type-Options'] = 'nosniff'
    return r
