"""Refuerzo guiado desde el banco público; no modifica calificaciones ni concursos."""
import json
import os
import pymysql
from django.http import JsonResponse
from contenido import entero, NIVELES

BANCO = """ FROM preguntas p JOIN actividades a ON a.id_actividad=p.id_actividad
 JOIN preguntas_temas pt ON pt.id_pregunta=p.id_pregunta JOIN temas_academicos t ON t.id_tema=pt.id_tema
 WHERE a.publicada=1 AND p.activa=1 AND p.codigo NOT LIKE 'EV%%' AND t.id_area=p.id_area
 AND EXISTS(SELECT 1 FROM opciones o WHERE o.id_pregunta=p.id_pregunta AND o.es_correcta=1) """

def manejar(c, metodo, ruta, d, est):
    if metodo=='GET' and ruta=='temas':
        c.execute('SELECT t.id_tema idTema,t.nombre tema,(SELECT nombre FROM areas WHERE id_area=t.id_area) materia,p.dificultad dificultad,COUNT(DISTINCT p.id_pregunta) cantidad '+BANCO+' GROUP BY t.id_tema,t.nombre,t.id_area,p.dificultad ORDER BY materia,t.nombre,p.dificultad',())
        return c.fetchall()
    if metodo!='POST' or not isinstance(d,dict): raise ValueError('Operación inválida.')
    if ruta=='iniciar':
        tema=entero(d.get('idTema'),1,2**63-1); nivel=d.get('dificultad','')
        if nivel and nivel not in NIVELES: raise ValueError('Dificultad inválida.')
        excl=d.get('excluir',[])
        if not isinstance(excl,list) or len(excl)>10: raise ValueError('Lista de preguntas inválida.')
        excl=[entero(x,1,2**63-1) for x in excl]
        c.execute('SELECT id_estudiante FROM estudiantes WHERE id_estudiante=%s FOR UPDATE',(est,))
        filtro=' AND t.id_tema=%s'; args=[tema]
        if nivel: filtro+=' AND p.dificultad=%s';args.append(nivel)
        if excl: filtro+=' AND p.id_pregunta NOT IN ('+','.join(['%s']*len(excl))+')';args.extend(excl)
        c.execute('SELECT p.id_pregunta idPregunta,p.enunciado,t.nombre objetivo,a.contenido_lectura lectura,a.id_actividad idActividad '+BANCO+filtro+''' ORDER BY (SELECT COUNT(*) FROM refuerzos r WHERE r.id_pregunta=p.id_pregunta AND r.id_estudiante=%s AND r.id_opcion IS NOT NULL),p.id_pregunta LIMIT 1''',tuple(args+[est]))
        item=c.fetchone()
        if not item: return {'agotado':True}
        c.execute('SELECT id_refuerzo idRefuerzo FROM refuerzos WHERE id_estudiante=%s AND id_pregunta=%s AND id_opcion IS NULL ORDER BY id_refuerzo DESC LIMIT 1',(est,item['idPregunta']))
        previo=c.fetchone()
        if previo: item['idRefuerzo']=previo['idRefuerzo']
        else:
            c.execute('INSERT INTO refuerzos(id_estudiante,id_pregunta,objetivo) VALUES(%s,%s,%s)',(est,item['idPregunta'],item['objetivo']))
            item['idRefuerzo']=c.lastrowid
        c.execute('SELECT id_opcion idOpcion,texto FROM opciones WHERE id_pregunta=%s ORDER BY orden',(item['idPregunta'],)); item['opciones']=c.fetchall()
        return item
    if ruta=='responder':
        ident=entero(d.get('idRefuerzo'),1,2**63-1); opcion=entero(d.get('idOpcion'),1,2**63-1)
        c.execute('SELECT r.id_pregunta,r.id_opcion FROM refuerzos r WHERE r.id_refuerzo=%s AND r.id_estudiante=%s FOR UPDATE',(ident,est)); r=c.fetchone()
        if not r: raise ValueError('Ejercicio inexistente.')
        if r['id_opcion'] is not None and r['id_opcion']!=opcion: raise ValueError('La respuesta ya fue registrada.')
        c.execute('SELECT texto elegida,es_correcta correcta FROM opciones WHERE id_opcion=%s AND id_pregunta=%s',(opcion,r['id_pregunta'])); resultado=c.fetchone()
        if not resultado: raise ValueError('Alternativa inválida.')
        c.execute('UPDATE refuerzos SET id_opcion=%s WHERE id_refuerzo=%s AND id_estudiante=%s AND id_opcion IS NULL',(opcion,ident,est))
        c.execute('SELECT p.explicacion,(SELECT texto FROM opciones WHERE id_pregunta=p.id_pregunta AND es_correcta=1 ORDER BY orden LIMIT 1) solucion FROM preguntas p WHERE p.id_pregunta=%s',(r['id_pregunta'],))
        return {**resultado,**c.fetchone()}
    raise ValueError('Ruta inválida.')

def atender(request,ruta,usuario):
    if usuario.get('rol')!='ESTUDIANTE': return JsonResponse({'mensaje':'Acceso reservado al estudiante.'},status=403)
    try:
        d=json.loads(request.body or b'{}')
        with pymysql.connect(host=os.getenv('DB_HOST','127.0.0.1'),port=int(os.getenv('DB_PORT','3306')),user=os.environ['DB_USER'],password=os.environ.get('DB_PASSWORD',''),database=os.getenv('DB_NAME','smartia_v2'),charset='utf8mb4',cursorclass=pymysql.cursors.DictCursor) as db:
            with db.cursor() as c:
                c.execute('SELECT e.id_estudiante FROM estudiantes e JOIN usuarios u USING(id_usuario) WHERE u.id_usuario=%s AND u.activo=1',(usuario['idUsuario'],)); fila=c.fetchone()
                if not fila: return JsonResponse({'mensaje':'Estudiante no encontrado.'},status=403)
                resultado=manejar(c,request.method,ruta,d,fila['id_estudiante'])
            db.commit()
        return JsonResponse(resultado,safe=not isinstance(resultado,(list,tuple)))
    except (ValueError,TypeError,KeyError) as e: return JsonResponse({'mensaje':str(e)},status=400)
    except pymysql.MySQLError: return JsonResponse({'mensaje':'No se pudo consultar el refuerzo.'},status=503)
