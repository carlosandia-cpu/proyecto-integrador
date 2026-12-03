"""Catálogo de prácticas generales; no modifica evaluaciones ni concursos."""
import secrets
from imagenes_practica import validar_imagen, MAX_TOTAL

NIVELES = ('BASICO', 'INTERMEDIO', 'AVANZADO')

def texto(d, campo, maximo, requerido=True):
    v = d.get(campo, '')
    if not isinstance(v, str) or len(v.strip()) > maximo or (requerido and not v.strip()):
        raise ValueError('Revisa el campo ' + campo)
    return v.strip()

def entero(v, minimo, maximo):
    if type(v) is not int or not minimo <= v <= maximo:
        raise ValueError('Número fuera del rango permitido.')
    return v

def area(c, id_area):
    c.execute('SELECT codigo FROM areas WHERE id_area=%s', (id_area,))
    fila = c.fetchone()
    if not fila or fila['codigo'] not in ('MAT', 'LECT'):
        raise ValueError('Selecciona Matemáticas o Comprensión lectora.')
    return fila['codigo']

def manejar(c, metodo, ruta, d):
    if metodo == 'GET' and ruta == 'contenido':
        c.execute('SELECT a.id_actividad idActividad,a.titulo,a.descripcion,a.dificultad,a.publicada,a.id_area idArea,ar.nombre area, (SELECT COUNT(*) FROM preguntas p WHERE p.id_actividad=a.id_actividad AND p.activa=1) preguntas FROM actividades a JOIN areas ar USING(id_area) ORDER BY a.id_actividad DESC')
        actividades = c.fetchall()
        c.execute('SELECT id_tema idTema,id_area idArea,nombre FROM temas_academicos ORDER BY nombre')
        return {'actividades': actividades, 'temas': c.fetchall()}
    if metodo == 'GET' and ruta.startswith('contenido/'):
        ident = int(ruta.split('/')[1])
        c.execute('SELECT id_actividad idActividad,titulo,contenido_lectura lectura FROM actividades WHERE id_actividad=%s',(ident,))
        actividad=c.fetchone()
        if not actividad: raise ValueError('Actividad inexistente.')
        c.execute('SELECT id_pregunta idPregunta,enunciado,explicacion,puntos FROM preguntas WHERE id_actividad=%s AND activa=1 ORDER BY id_pregunta',(ident,))
        preguntas=c.fetchall()
        for p in preguntas:
            c.execute('SELECT texto,es_correcta correcta FROM opciones WHERE id_pregunta=%s ORDER BY orden',(p['idPregunta'],))
            p['opciones']=c.fetchall()
            c.execute('SELECT t.nombre FROM preguntas_temas pt JOIN temas_academicos t USING(id_tema) WHERE pt.id_pregunta=%s',(p['idPregunta'],))
            p['temas']=[t['nombre'] for t in c.fetchall()]
        return {**actividad,'preguntas':preguntas}
    if not isinstance(d,dict): raise ValueError('Datos inválidos.')
    if metodo == 'POST' and ruta == 'contenido-temas':
        id_area=entero(d.get('idArea'),1,65535); area(c,id_area)
        nombre=texto(d,'nombre',120)
        c.execute('SELECT 1 FROM temas_academicos WHERE id_area=%s AND nombre=%s',(id_area,nombre))
        if c.fetchone(): raise ValueError('El tema ya existe en esta materia.')
        c.execute('INSERT INTO temas_academicos(id_area,codigo,nombre) VALUES(%s,%s,%s)',(id_area,'T-'+secrets.token_hex(12),nombre))
        return {'estado':'GUARDADO','idTema':c.lastrowid}
    if metodo != 'POST' or ruta != 'contenido': raise ValueError('Operación inválida.')
    id_area=entero(d.get('idArea'),1,65535); codigo_area=area(c,id_area)
    titulo=texto(d,'titulo',180); descripcion=texto(d,'descripcion',1500)
    lectura=texto(d,'lectura',12000,codigo_area=='LECT') if codigo_area=='LECT' else None
    nivel=d.get('dificultad')
    if nivel not in NIVELES: raise ValueError('Dificultad inválida.')
    preguntas=d.get('preguntas')
    if not isinstance(preguntas,list) or not 1<=len(preguntas)<=20: raise ValueError('Agrega entre 1 y 20 preguntas.')
    imagen_lectura=validar_imagen(d.get('imagenLectura')) if codigo_area=='LECT' else None
    total_imagenes=len(imagen_lectura[1]) if imagen_lectura else 0
    validadas=[]
    for p in preguntas:
        if not isinstance(p,dict): raise ValueError('Pregunta inválida.')
        enunciado=texto(p,'enunciado',2000); explicacion=texto(p,'explicacion',2000)
        puntos=entero(p.get('puntos'),1,20)
        tema=entero(p.get('idTema'),1,2**63-1)
        c.execute('SELECT 1 FROM temas_academicos WHERE id_tema=%s AND id_area=%s',(tema,id_area))
        if not c.fetchone(): raise ValueError('Selecciona un tema de la materia elegida.')
        opciones=p.get('opciones')
        if not isinstance(opciones,list) or not 2<=len(opciones)<=8: raise ValueError('Cada pregunta necesita entre 2 y 8 opciones.')
        opciones=[texto({'opcion':o},'opcion',600) for o in opciones]
        if len({o.casefold() for o in opciones})!=len(opciones): raise ValueError('No repitas opciones en una pregunta.')
        correcta=entero(p.get('correcta'),0,len(opciones)-1)
        imagen=validar_imagen(p.get('imagen'))
        total_imagenes+=len(imagen[1]) if imagen else 0
        if total_imagenes>MAX_TOTAL: raise ValueError('Las imágenes de una práctica no pueden superar 3 MB en total.')
        validadas.append((enunciado,explicacion,puntos,tema,opciones,correcta,imagen))
    total_puntos=sum(p[2] for p in validadas)
    if total_puntos!=20: raise ValueError(f'El puntaje total debe ser 20 (actual: {total_puntos}).')
    c.execute('INSERT INTO actividades(codigo,id_area,titulo,descripcion,contenido_lectura,dificultad,publicada) VALUES(%s,%s,%s,%s,%s,%s,1)',('ACT-'+secrets.token_hex(12),id_area,titulo,descripcion,lectura,nivel))
    ident=c.lastrowid
    if imagen_lectura:
        c.execute('INSERT INTO imagenes_practica_lectura(id_actividad,tipo_mime,contenido) VALUES(%s,%s,%s)',(ident,*imagen_lectura))
    for enunciado,explicacion,puntos,tema,opciones,correcta,imagen in validadas:
        c.execute('INSERT INTO preguntas(codigo,id_area,id_actividad,enunciado,explicacion,dificultad,puntos,activa) VALUES(%s,%s,%s,%s,%s,%s,%s,1)',('P-'+secrets.token_hex(12),id_area,ident,enunciado,explicacion,nivel,puntos))
        pid=c.lastrowid
        if imagen:
            c.execute('INSERT INTO imagenes_practica_pregunta(id_pregunta,tipo_mime,contenido) VALUES(%s,%s,%s)',(pid,*imagen))
        c.executemany('INSERT INTO opciones(id_pregunta,texto,es_correcta,orden) VALUES(%s,%s,%s,%s)',[(pid,o,int(i==correcta),i+1) for i,o in enumerate(opciones)])
        c.execute('INSERT INTO preguntas_temas(id_pregunta,id_tema) VALUES(%s,%s)',(pid,tema))
    return {'estado':'PUBLICADA','idActividad':ident}
