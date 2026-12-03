"""Publicación institucional y consultas web de concursos. Spring califica los intentos."""
import os
import secrets
import pymysql
from django.http import JsonResponse
from django.utils.crypto import salted_hmac
from contenido import texto, entero, area, NIVELES
from imagenes_practica import validar_imagen, MAX_TOTAL


def gestionar(c, metodo, ruta, d):
    if metodo == 'GET' and ruta == 'concursos':
        c.execute('''SELECT co.id_concurso idConcurso,co.titulo,co.descripcion,co.estado,co.duracion_minutos duracionMinutos,
             a.nombre area,COUNT(cp.id_pregunta) preguntas,MAX(p.dificultad+0) nivel,
             (SELECT COUNT(*) FROM intentos_concurso i WHERE i.id_concurso=co.id_concurso AND i.estado='FINALIZADO') finalizados
             FROM concursos co LEFT JOIN areas a USING(id_area) LEFT JOIN concurso_preguntas cp USING(id_concurso)
             LEFT JOIN preguntas p USING(id_pregunta) GROUP BY co.id_concurso,co.titulo,co.descripcion,co.estado,co.duracion_minutos,a.nombre ORDER BY co.id_concurso DESC''')
        return c.fetchall()
    if metodo != 'POST' or ruta != 'concursos' or not isinstance(d,dict):
        raise ValueError('Operación inválida.')
    id_area=entero(d.get('idArea'),1,65535); codigo_area=area(c,id_area)
    titulo=texto(d,'titulo',180); descripcion=texto(d,'descripcion',1500)
    duracion=entero(d.get('duracionMinutos'),1,120)
    minimo=30 if codigo_area=='LECT' else 60
    segundos=entero(d.get('tiempoPreguntaSegundos',minimo),minimo,600)
    lectura=texto(d,'lectura',12000) if codigo_area=='LECT' else None
    nivel=d.get('dificultad')
    if nivel not in NIVELES: raise ValueError('Dificultad inválida.')
    preguntas=d.get('preguntas')
    if not isinstance(preguntas,list) or not 1<=len(preguntas)<=20: raise ValueError('Agrega entre 1 y 20 preguntas.')
    validadas=[]
    total_imagenes=0
    for p in preguntas:
        if not isinstance(p,dict): raise ValueError('Pregunta inválida.')
        enunciado=texto(p,'enunciado',2000); explicacion=texto(p,'explicacion',2000)
        puntos=entero(p.get('puntos'),1,20); tema=entero(p.get('idTema'),1,2**63-1)
        c.execute('SELECT 1 FROM temas_academicos WHERE id_tema=%s AND id_area=%s',(tema,id_area))
        if not c.fetchone(): raise ValueError('Selecciona un tema de la materia elegida.')
        opciones=p.get('opciones')
        if not isinstance(opciones,list) or not 2<=len(opciones)<=8: raise ValueError('Cada pregunta necesita entre 2 y 8 opciones.')
        opciones=[texto({'opcion':o},'opcion',600) for o in opciones]
        if len({o.casefold() for o in opciones})!=len(opciones): raise ValueError('No repitas alternativas.')
        correcta=entero(p.get('correcta'),0,len(opciones)-1)
        imagen=validar_imagen(p.get("imagen"))
        total_imagenes+=len(imagen[1]) if imagen else 0
        if total_imagenes>MAX_TOTAL: raise ValueError("Las imágenes del concurso no pueden superar 3 MB en total.")
        validadas.append((enunciado,explicacion,puntos,tema,opciones,correcta,imagen))
    total_puntos=sum(p[2] for p in validadas)
    if total_puntos!=20: raise ValueError(f'El puntaje total debe ser 20 (actual: {total_puntos}).')
    c.execute('INSERT INTO concursos(codigo,id_area,titulo,descripcion,duracion_minutos,max_intentos,estado) VALUES(%s,%s,%s,%s,%s,3,\'PUBLICADO\')',('C-'+secrets.token_hex(12),id_area,titulo,descripcion,duracion))
    ident=c.lastrowid
    c.execute('UPDATE concursos SET tiempo_pregunta_segundos=%s,contenido_lectura=%s WHERE id_concurso=%s',(segundos,lectura,ident))
    # El backend de usuario excluye los códigos EV% de los bancos reutilizables.
    # EV-C distingue preguntas competitivas sin exponerlas como refuerzo.
    for orden,(enunciado,explicacion,puntos,tema,opciones,correcta,imagen) in enumerate(validadas,1):
        c.execute('INSERT INTO preguntas(codigo,id_area,id_actividad,enunciado,explicacion,dificultad,puntos,activa) VALUES(%s,%s,NULL,%s,%s,%s,%s,1)',('EV-C-'+secrets.token_hex(12),id_area,enunciado,explicacion,nivel,puntos))
        pid=c.lastrowid
        if imagen: c.execute("INSERT INTO imagenes_practica_pregunta(id_pregunta,tipo_mime,contenido) VALUES(%s,%s,%s)",(pid,*imagen))
        c.executemany('INSERT INTO opciones(id_pregunta,texto,es_correcta,orden) VALUES(%s,%s,%s,%s)',[(pid,o,int(i==correcta),i+1) for i,o in enumerate(opciones)])
        c.execute('INSERT INTO preguntas_temas(id_pregunta,id_tema) VALUES(%s,%s)',(pid,tema))
        c.execute('INSERT INTO concurso_preguntas(id_concurso,id_pregunta,orden) VALUES(%s,%s,%s)',(ident,pid,orden))
    return {'estado':'PUBLICADO','idConcurso':ident}


def consultar(ruta, usuario):
    if usuario.get('rol') != 'ESTUDIANTE':
        return JsonResponse({'mensaje':'Consulta reservada al estudiante.'},status=403)
    try:
        with pymysql.connect(host=os.getenv('DB_HOST','127.0.0.1'),port=int(os.getenv('DB_PORT','3306')),user=os.environ['DB_USER'],password=os.environ.get('DB_PASSWORD',''),database=os.getenv('DB_NAME','smartia_v2'),charset='utf8mb4',cursorclass=pymysql.cursors.DictCursor) as db:
            with db.cursor() as c:
                if ruta == 'concursos-web/niveles':
                    c.execute('''SELECT co.id_concurso idConcurso,MAX(p.dificultad+0) nivel,a.nombre area FROM concursos co LEFT JOIN areas a USING(id_area) LEFT JOIN concurso_preguntas cp USING(id_concurso) LEFT JOIN preguntas p USING(id_pregunta) WHERE co.estado='PUBLICADO' GROUP BY co.id_concurso,a.nombre''')
                    return JsonResponse(c.fetchall(),safe=False)
                partes=ruta.split('/')
                if len(partes)!=3 or partes[1]!='ranking' or not partes[2].isdigit() or len(partes[2])>18:
                    return JsonResponse({'mensaje':'Ruta inválida.'},status=404)
                ident=int(partes[2])
                c.execute("SELECT 1 FROM concursos WHERE id_concurso=%s AND estado IN ('PUBLICADO','CERRADO')",(ident,))
                if not c.fetchone(): return JsonResponse({'mensaje':'Concurso inexistente.'},status=404)
                c.execute('''SELECT x.id_estudiante,x.id_usuario,x.puntaje,x.segundos,x.intentos,
                       (SELECT GROUP_CONCAT(DISTINCT ins.nombre ORDER BY ins.nombre SEPARATOR ' / ')
                        FROM matriculas m JOIN secciones_escolares s USING(id_seccion) JOIN instituciones ins USING(id_institucion)
                        WHERE m.id_estudiante=x.id_estudiante AND m.activa=1 AND s.activo=1 AND ins.activo=1) colegio
                    FROM (SELECT i.id_estudiante,e.id_usuario,i.puntaje_obtenido puntaje,
                          TIMESTAMPDIFF(SECOND,i.inicio_en,i.fin_en) segundos,
                          COUNT(*) OVER(PARTITION BY i.id_estudiante) intentos,
                          ROW_NUMBER() OVER(PARTITION BY i.id_estudiante ORDER BY i.puntaje_obtenido DESC,TIMESTAMPDIFF(SECOND,i.inicio_en,i.fin_en),i.id_intento) fila
                          FROM intentos_concurso i JOIN estudiantes e USING(id_estudiante)
                          JOIN usuarios u USING(id_usuario) WHERE i.id_concurso=%s AND i.estado='FINALIZADO' AND i.fin_en IS NOT NULL AND u.activo=1) x
                    WHERE x.fila=1 ORDER BY x.puntaje DESC,x.segundos,x.id_estudiante''',(ident,))
                filas=c.fetchall()
                resultado=[]
                for posicion,f in enumerate(filas,1):
                    alias=salted_hmac('smartia-ranking',f"{ident}:{f['id_estudiante']}",algorithm='sha256').hexdigest()[:10].upper()
                    resultado.append({'posicion':posicion,'estudiante':'Participante '+alias,'esMio':f['id_usuario']==usuario['idUsuario'], 'colegio':f['colegio'] or 'Sin colegio registrado','mejorPuntaje':f['puntaje'],'tiempoSegundos':f['segundos'],'intentosRealizados':f['intentos']})
                return JsonResponse(resultado,safe=False)
    except pymysql.MySQLError:
        return JsonResponse({'mensaje':'No se pudo consultar el concurso.'},status=503)
