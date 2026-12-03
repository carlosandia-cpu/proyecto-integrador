import json,os,base64,secrets,sys,uuid
from http.client import HTTPConnection
from http.cookies import SimpleCookie
from pathlib import Path
import pymysql
class Cliente:
 def __init__(self):self.cookies={};self.host=8000
 def req(self,path,method="GET",data=None,code=200):
  c=HTTPConnection('127.0.0.1',self.host,timeout=35)
  h={'Cookie':'; '.join(f'{k}={v}' for k,v in self.cookies.items()),'X-CSRFToken':self.cookies.get('csrftoken',''),'Content-Type':'application/json','Origin':'http://127.0.0.1:8000'}
  c.request(method,path,None if data is None else json.dumps(data),h)
  r=c.getresponse();raw=r.read()
  for k,v in r.getheaders():
   if k.lower()=='set-cookie':
    co=SimpleCookie();co.load(v);self.cookies.update({k:x.value for k,x in co.items()})
  assert r.status in ([code] if isinstance(code,int) else code),(path,r.status,raw[:300])
  c.close();return json.loads(raw) if raw and 'json' in (r.getheader('Content-Type') or '') else raw
 def login(self,mail,pw):
  self.req('/sesion');return self.req('/sesion/ingresar','POST',{'correo':mail,'clave':pw})
def ok(label):print('OK',label,flush=True)
# Esta prueba crea cuentas y adelanta un vencimiento en la base de ensayo.
if os.getenv('SMARTIA_ENSAYO_AISLADO')!='1':raise SystemExit('Usa una instancia vacía exclusiva para pruebas. Define SMARTIA_ENSAYO_AISLADO=1 en esa terminal.')
A,D,E,O=Cliente(),Cliente(),Cliente(),Cliente()
admin=os.environ['SMARTIA_ADMIN_EMAIL']; apw=os.environ['SMARTIA_ADMIN_PASSWORD'];pw=secrets.token_urlsafe(20)
A.login(admin,apw);ok('Sesión web administrativa y verificación CSRF')
R='/api/admin/'
for rol,key in [('DOCENTE','docente'),('ESTUDIANTE','alumna'),('ESTUDIANTE','externa')]:
 A.req(R+'usuarios','POST',dict(nombre=key.title(),apellidos='Ensayo',correo=key+'@ensayo.test',rol=rol,password=pw,grado=5,seccion='A'),201)
A.req(R+'instituciones','POST',dict(codigo='ENSAYO',nombre='Institución de ensayo'),201)
iid=A.req(R+'instituciones')[0]['idInstitucion']
sec=A.req(R+'secciones','POST',dict(idInstitucion=iid,nivel='SECUNDARIA',grado=5,letra='A',anio=2026),201)
sid=A.req(R+'secciones')[0]['idSeccion'];did=A.req(R+'docentes')[0]['idDocente']
for area in (1,2):A.req(R+'asignaciones','POST',dict(idDocente=did,idSeccion=sid,idArea=area),201)
D.login('docente@ensayo.test',pw);eid=E.login('alumna@ensayo.test',pw)['idEstudiante'];oid=O.login('externa@ensayo.test',pw)['idEstudiante']
E.req(R+'usuarios',code=403);D.req(R+'usuarios',code=403);ok('Cuentas y organización escolar con administración Django; dos roles denegados')
E.req('/api/escuela/solicitudes','POST',dict(codigoInvitacion=sec['codigoInvitacion']),[200,201]);assert E.req('/api/escuela/mis-secciones')==[]
sol=D.req(f'/api/escuela/docente/secciones/{sid}/solicitudes')[0];D.req(f"/api/escuela/docente/solicitudes/{sol['idSolicitud']}/resolver",'POST',dict(aprobar=True))
assert E.req('/api/escuela/mis-secciones')[0]['idSeccion']==sid
D.req(f'/api/escuela/docente/estudiantes/{oid}/diagnostico',code=403);ok('WEB-01 y WEB-02 matrícula pendiente, aprobación y rechazo de acceso ajeno')
def practica(a):
 r=E.req('/api/actividades/intentos','POST',dict(idEstudiante=eid,idActividad=a),201);p='/api/actividades/intentos/'+str(r['idIntentoActividad']);st=E.req(p+'/estado')
 if a==2:
  assert 290<=st['segundosRestantes']<=300;E.req(p+'/finalizar-lectura','POST')
 qs=E.req(p+'/preguntas')
 for q in qs:
  cid=E.req(p+'/control/iniciar','POST')['preguntaActual'];assert cid==q['idPregunta']
  E.req(f'{p}/control/{cid}/responder','POST',dict(idPregunta=cid,idOpcion=q['opciones'][0]['idOpcion']))
 r=E.req(p+'/finalizar','POST');assert r['correctas']==len(qs) and r['porcentajeAciertos']==100
 if a==2:assert r['aprobado']
for a in [1,2,1,2,1,2]:practica(a)
ok('HU-01/02 seis prácticas; lectura de 300 s, avance anticipado, aciertos y aprobación')
ref=E.req('/api/kairos/refuerzos','POST');rev=E.req('/api/kairos/refuerzos/'+str(ref['idRefuerzo'])+'/responder','POST',{'idOpcion':ref['opciones'][0]['idOpcion']});assert rev['solucion']
assert E.req('/api/kairos/refuerzos/evolucion');ok('HU-03/09 refuerzo por diagnóstico, solución e historial cronológico')
forms='/api/evaluaciones'
form=dict(idSeccion=sid,idArea=2,titulo='Comprensión del huerto',descripcion='Ensayo de evaluación',duracionMinutos=5,tiempoPreguntaSegundos=30,segundosLectura=60,accionVencimiento='AVANZAR',restriccionSalida='PENALIZAR',lectura='El grupo sembró semillas después de limpiar el terreno.',preguntas=[dict(enunciado=x,puntos=10,opciones=[dict(texto='Semillas',correcta=True),dict(texto='Piedras',correcta=False)]) for x in ['¿Qué sembraron?','Identifica lo que plantó el grupo.']],preguntasBanco=[])
fid=D.req(forms+'/docente/formulario','POST',form,[200,201])['idEvaluacion'];r=forms+'/estudiante/'+str(fid)
O.req(r+'/estado',code=404);E.req(r+'/preguntas',code=403)
assert E.req(r+'/iniciar','POST')['etapa']=='LECTURA'
q=E.req(r+'/continuar','POST')['pregunta'];assert 'correcta' not in q['opciones'][0]
st=E.req(r+'/penalizar?indice=0&etapa=PREGUNTAS','POST');assert st['indicePregunta']==1
assert E.req(r+'/penalizar?indice=0&etapa=PREGUNTAS','POST')['indicePregunta']==1
q=st['pregunta'];st=E.req(r+'/responder','POST',dict(idPregunta=q['idPregunta'],idOpcion=q['opciones'][0]['idOpcion']))
assert st['resultado']['puntaje']==10 and st['resultado']['maximo']==20
assert D.req(f'{forms}/docente/{fid}/resultados')[0]['puntaje']==10
ok('WEB-03/04/05 formulario, lectura previa, penalización idempotente y nota 10/20')
h=f'/api/escuela/docente/estudiantes/{eid}/historial/pagina'
p1=D.req(h);p2=D.req(h+'?pagina=1');assert p1['total']==7 and len(p1['filas'])==5 and len(p2['filas'])==2
assert D.req(h+'?tipo=EVALUACION')['total']==1
ok('WEB-06 historial del docente: 7 resultados, páginas 5 + 2 y filtro oficial')
chat=E.req('/api/kairos/conversaciones','POST',code=201)['idConversacion']
cr=f'/api/kairos/conversaciones/{chat}'
O.req(cr+'/mensajes',code=404);E.req(cr+'/preguntar','POST',dict(pregunta='Revisa mi progreso'),503)
E.req(cr,'DELETE');E.req(cr+'/mensajes',code=404);ok('WEB-07/08 diagnóstico, propiedad y borrado de chat; error controlado sin clave Gemini')
db=pymysql.connect(host='127.0.0.1',port=int(os.getenv('DB_PORT','3306')),user=os.environ['DB_USER'],password=os.getenv('DB_PASSWORD',''),database='smartia_expo',autocommit=True)
with db.cursor() as c:
 for co in (1,2,3):
  t=E.req('/api/intentos','POST',dict(idEstudiante=eid,idConcurso=co),[200,201])['idIntento'];rt=f'/api/intentos/{t}'
  st=E.req(rt+'/control/iniciar','POST');q=st['preguntaActual'];assert 55<=st['preguntas'][0]['segundosRestantes']<=60
  st=E.req(f'{rt}/control/{q}/penalizar','POST')
  while st['preguntaActual'] is not None:
   q=st['preguntaActual'];st=E.req(f'{rt}/control/{q}/penalizar','POST')
  res=E.req(rt+'/finalizar','POST');assert res['puntaje']==0
  assert E.req('/api/kairos/refuerzos/revision/concurso/'+str(t))

 assert E.req('/api/intentos/estado/1')['intentosDisponibles']==0
 E.req('/api/intentos','POST',dict(idEstudiante=eid,idConcurso=1),409)
 c.execute("SELECT TIMESTAMPDIFF(MINUTE,NOW(),desbloqueo) FROM oportunidades_concurso WHERE id_estudiante=%s",(eid,));assert 1438<=c.fetchone()[0]<=1440
 c.execute("UPDATE oportunidades_concurso SET desbloqueo=NOW()-INTERVAL 1 SECOND WHERE id_estudiante=%s",(eid,))
 assert E.req('/api/intentos/estado/1')['intentosDisponibles']==3
 c.execute("SELECT id_concurso FROM concursos WHERE codigo='CON-LECT-HUERTO'");co=c.fetchone()[0]
 t=E.req('/api/intentos','POST',dict(idEstudiante=eid,idConcurso=co),[200,201])['idIntento']
 st=E.req(f'/api/intentos/{t}/control/iniciar','POST');assert 25<=st['preguntas'][0]['segundosRestantes']<=30
ok('HU-04–07 concursos: 60/30 s, penalización, tres inicios, bloqueo 24 h y renovación con reloj de BD adelantado en el ensayo')
# Prueba de expiración con reloj de BD controlado, publicación y formato de imagen.
temp=D.req(forms+'/docente/formulario','POST',dict(form,titulo='Prueba de vencimiento',idArea=1,lectura='',segundosLectura=None,tiempoPreguntaSegundos=10,accionVencimiento='FINALIZAR'),[200,201])['idEvaluacion']
ruta=forms+'/estudiante/'+str(temp)
E.req(ruta+'/iniciar','POST')
with db.cursor() as c:c.execute("UPDATE sesiones_evaluacion SET pregunta_iniciada_en=NOW()-INTERVAL 12 SECOND WHERE id_evaluacion=%s",(temp,))
assert E.req(ruta+'/estado')['etapa']=='FINALIZADA'
D.req(forms+'/docente/'+str(temp)+'/publicacion','PUT',{'publicada':False})
assert temp not in [x['idEvaluacion'] for x in E.req(forms+'/estudiante')]
ok('Vencimiento de pregunta en servidor y retiro de una evaluación sin perder la entrega')
# Envío multipart por el mismo origen de React y acceso autenticado al recurso.
boundary='MultipartSmartIA'
img=(Path(__file__).with_name('capturas')/'Android_Inicio.png').read_bytes()
mp=(f'--{boundary}\r\nContent-Disposition: form-data; name="archivo"; filename="lectura.png"\r\nContent-Type: image/png\r\n\r\n').encode()+img+f'\r\n--{boundary}--\r\n'.encode()
conn=HTTPConnection('127.0.0.1',8000);conn.request('POST',forms+'/docente/imagenes',mp,{'Content-Type':'multipart/form-data; boundary='+boundary,'Cookie':'; '.join(f'{k}={v}' for k,v in D.cookies.items()),'X-CSRFToken':D.cookies['csrftoken'],'Origin':'http://127.0.0.1:8000'});rr=conn.getresponse();content=rr.read();assert rr.status in (200,201),(rr.status,content[:200]);imgid=json.loads(content)['idImagen']
assert D.req(forms+'/imagenes/'+str(imgid))==img
O.req(forms+'/imagenes/'+str(imgid),code=404)
ok('PNG de evaluación: subida desde Django, recuperación por docente y aislamiento de otro alumno')
from playwright.sync_api import sync_playwright
out=Path('capturas_del_ensayo');out.mkdir(exist_ok=True)
with sync_playwright() as pl:
 b=pl.chromium.launch(executable_path=os.getenv('CHROMIUM_PATH'),args=['--no-sandbox','--disable-dev-shm-usage'])
 for user,clave,file,visible in [('docente',pw,'Docente','Mis secciones'),('alumna',pw,'Estudiante','Matemáticas'),('admin',apw,'Administrador','Registrar colegio')]:
  pg=b.new_page(viewport={'width':1280,'height':850});pg.goto('http://127.0.0.1:8000')
  pg.get_by_placeholder('correo@ejemplo.com').fill(user+'@ensayo.test')
  pg.get_by_placeholder('Ingresa tu contraseña').fill(clave);pg.get_by_role('button',name='Iniciar sesión').click()
  pg.get_by_text(visible,exact=False).first.wait_for();pg.reload();pg.get_by_text(visible,exact=False).first.wait_for()
  if user=='docente':
   pg.get_by_role('button',name='Alumna Ensayo',exact=False).first.click()
   pg.get_by_text('Historial de resultados').wait_for();pg.get_by_role('button',name='Siguiente',exact=False).first.wait_for()
   pg.get_by_role('button',name='Siguiente',exact=False).first.click()
   pg.get_by_text('Página 2 de',exact=False).wait_for()
  pg.screenshot(path=str(out/(file+'.png')));pg.close()
 b.close()
ok('Chromium: acceso de tres roles, recarga de sesión, navegación del historial y capturas de datos de ensayo')
