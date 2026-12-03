import json
import os
import re
import secrets
import bcrypt
import pymysql
from django.http import JsonResponse
from contenido import manejar as manejar_contenido
from concursos_web import gestionar as gestionar_concursos

SECCIONES="""SELECT s.id_seccion idSeccion,s.id_institucion idInstitucion,i.nombre institucion,s.nivel,s.grado,s.letra,s.anio,s.codigo_invitacion codigoInvitacion,s.activo FROM secciones_escolares s JOIN instituciones i USING(id_institucion) ORDER BY s.anio DESC,i.nombre,s.grado,s.letra"""
LISTAS={
    "instituciones":"SELECT id_institucion idInstitucion,codigo,nombre,activo FROM instituciones ORDER BY nombre",
    "secciones":SECCIONES,
    "usuarios":"SELECT id_usuario idUsuario,nombre,apellidos,correo,rol,activo FROM usuarios ORDER BY apellidos,nombre",
    "materias":"SELECT id_area idArea,codigo,nombre FROM areas ORDER BY nombre",
    "docentes":"SELECT d.id_docente idDocente,u.id_usuario idUsuario,u.nombre,u.apellidos,u.activo FROM docentes d JOIN usuarios u USING(id_usuario) WHERE u.activo=1 ORDER BY u.apellidos",
    "asignaciones":"""SELECT d.id_docente idDocente,u.id_usuario idUsuario,s.id_institucion idInstitucion,s.id_seccion idSeccion,a.id_area idArea,CONCAT(u.nombre,' ',u.apellidos) docente,a.nombre materia,i.nombre institucion,s.nivel,s.grado,s.letra,s.anio FROM docente_seccion_materia d JOIN docentes p USING(id_docente) JOIN usuarios u ON u.id_usuario=p.id_usuario JOIN areas a USING(id_area) JOIN secciones_escolares s USING(id_seccion) JOIN instituciones i USING(id_institucion) ORDER BY i.nombre,s.anio,s.grado,s.letra,a.nombre""",
    "matriculas":"""SELECT m.id_matricula idMatricula,u.id_usuario idUsuario,s.id_institucion idInstitucion,s.id_seccion idSeccion,CONCAT(u.nombre,' ',u.apellidos) alumno,i.nombre institucion,s.nivel,s.grado,s.letra,s.anio FROM matriculas m JOIN estudiantes e USING(id_estudiante) JOIN usuarios u USING(id_usuario) JOIN secciones_escolares s USING(id_seccion) JOIN instituciones i USING(id_institucion) WHERE m.activa=1 ORDER BY u.apellidos"""
}
def word(d,key,n):
    value=d.get(key)
    if not isinstance(value,str) or not 1<=len(value.strip())<=n:raise ValueError("Revisa el campo "+key)
    return value.strip()

def sync(c):
    # docente_estudiante conserva las asignaciones anteriores a la matrícula escolar.
    c.execute("""DELETE de FROM docente_estudiante de JOIN matriculas m ON m.id_estudiante=de.id_estudiante
        WHERE NOT EXISTS (SELECT 1 FROM matriculas x JOIN docente_seccion_materia d ON d.id_seccion=x.id_seccion JOIN secciones_escolares s ON s.id_seccion=x.id_seccion JOIN instituciones i ON i.id_institucion=s.id_institucion WHERE x.activa=1 AND s.activo=1 AND i.activo=1 AND x.id_estudiante=de.id_estudiante AND d.id_docente=de.id_docente)""")
    c.execute("""INSERT IGNORE INTO docente_estudiante(id_docente,id_estudiante) SELECT DISTINCT d.id_docente,m.id_estudiante FROM docente_seccion_materia d JOIN matriculas m USING(id_seccion) JOIN secciones_escolares s USING(id_seccion) JOIN instituciones i USING(id_institucion) WHERE m.activa=1 AND s.activo=1 AND i.activo=1""")

def handle(c,method,route,d,actor):
    if route == "concursos": return gestionar_concursos(c,method,route,d)
    if route == "contenido" or route == "contenido-temas" or route.startswith("contenido/"):
        return manejar_contenido(c,method,route,d)
    parts=route.split("/"); entity=parts[0]; ident=int(parts[1]) if len(parts)==2 else None
    if method=="GET" and route in LISTAS:
        c.execute(LISTAS[route]);return c.fetchall()
    if method=="GET" and route=="resumen":
        c.execute("""SELECT (SELECT COUNT(*) FROM instituciones WHERE activo=1) instituciones,(SELECT COUNT(*) FROM secciones_escolares WHERE activo=1) secciones,(SELECT COUNT(*) FROM docentes) docentes,(SELECT COUNT(*) FROM estudiantes) estudiantes,(SELECT COUNT(*) FROM solicitudes_matricula WHERE estado='PENDIENTE') solicitudesPendientes""")
        return c.fetchone()
    if entity=="matriculas" and ident and method=="DELETE":
        c.execute("UPDATE matriculas SET activa=0 WHERE id_matricula=%s",(ident,));sync(c);return {"estado":"BAJA"}
    if entity=="asignaciones" and method in ("POST","DELETE"):
        ids=tuple(int(d[k]) for k in ("idDocente","idSeccion","idArea"))
        if method=="POST":
            c.execute("""SELECT 1 FROM secciones_escolares s JOIN instituciones i USING(id_institucion),docentes d JOIN usuarios u USING(id_usuario) WHERE s.id_seccion=%s AND d.id_docente=%s AND s.activo=1 AND i.activo=1 AND u.activo=1""",(ids[1],ids[0]))
            if not c.fetchone():raise ValueError("Selecciona una sección y un docente activos.")
            c.execute("INSERT IGNORE INTO docente_seccion_materia(id_docente,id_seccion,id_area) VALUES(%s,%s,%s)",ids)
        else:c.execute("DELETE FROM docente_seccion_materia WHERE id_docente=%s AND id_seccion=%s AND id_area=%s",ids)
        sync(c);return {"estado":"GUARDADO"}
    create=method=="POST" and ident is None
    if not create and not (method=="PUT" and ident): raise ValueError("Operación inválida")
    activo=int(bool(d.get("activo",True)))
    if entity=="instituciones":
        code=word(d,"codigo",24).upper();name=word(d,"nombre",180)
        if not re.fullmatch(r"[A-Z0-9_-]{2,24}",code):raise ValueError("Código inválido")
        if create:c.execute("INSERT INTO instituciones(codigo,nombre) VALUES(%s,%s)",(code,name))
        else:c.execute("UPDATE instituciones SET codigo=%s,nombre=%s,activo=%s WHERE id_institucion=%s",(code,name,activo,ident));sync(c)
    elif entity=="secciones":
        grade=int(d["grado"]);year=int(d["anio"]);level=d["nivel"];letter=word(d,"letra",10).upper()
        if level not in ("PRIMARIA","SECUNDARIA") or not 1<=grade<=(6 if level=="PRIMARIA" else 5) or not 2020<=year<=2100:raise ValueError("Revisa grado, nivel y año.")
        vals=(int(d["idInstitucion"]),level,grade,letter,year)
        if create:
            code=secrets.token_hex(5).upper()
            c.execute("INSERT INTO secciones_escolares(id_institucion,nivel,grado,letra,anio,codigo_invitacion) VALUES(%s,%s,%s,%s,%s,%s)",(*vals,code))
            return {"codigoInvitacion":code}
        c.execute("SELECT id_institucion,anio FROM secciones_escolares WHERE id_seccion=%s FOR UPDATE",(ident,));old=c.fetchone()
        if not old:raise ValueError("Sección inexistente")
        if (old["anio"],old["id_institucion"])!=(year,vals[0]):
            c.execute("SELECT 1 FROM matriculas WHERE id_seccion=%s LIMIT 1",(ident,))
            if c.fetchone():raise ValueError("La sección tiene historial. Crea otra para cambiar de colegio o año.")
        c.execute("UPDATE secciones_escolares SET id_institucion=%s,nivel=%s,grado=%s,letra=%s,anio=%s,activo=%s WHERE id_seccion=%s",(*vals,activo,ident));sync(c)
    elif entity=="usuarios":
        name=word(d,"nombre",100);last=word(d,"apellidos",120);mail=word(d,"correo",180).lower()
        if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+",mail):raise ValueError("Correo inválido.")
        if create:
            role=d["rol"];pw=d["password"].encode()
            if role != "DOCENTE" or not 10<=len(pw)<=72:raise ValueError("Solo se registran docentes desde administración. Contraseña de 10–72 bytes.")
            c.execute("INSERT INTO usuarios(nombre,apellidos,correo,rol,hash_password) VALUES(%s,%s,%s,%s,%s)",(name,last,mail,role,bcrypt.hashpw(pw,bcrypt.gensalt()).decode()))
            ident=c.lastrowid
            if role=="DOCENTE":
                c.execute("INSERT INTO docentes(id_usuario) VALUES(%s)",(ident,))
                docente=c.lastrowid
                assignments=d.get("asignaciones",[])
                if not isinstance(assignments,list) or len(assignments)>100:raise ValueError("Asignaciones inválidas.")
                for assignment in assignments:
                    if not isinstance(assignment,dict):raise ValueError("Asignación inválida.")
                    handle(c,"POST","asignaciones",{"idDocente":docente,"idSeccion":assignment["idSeccion"],"idArea":assignment["idArea"]},actor)
        else:
            if ident==actor and not activo:raise ValueError("Tu cuenta debe permanecer activa.")
            c.execute("UPDATE usuarios SET nombre=%s,apellidos=%s,correo=%s,activo=%s WHERE id_usuario=%s",(name,last,mail,activo,ident))
    else:raise ValueError("Recurso desconocido.")
    return {"estado":"GUARDADO"}

def administrar(request,route,actor):
    try:
        payload=json.loads(request.body or b"{}")
        with pymysql.connect(host=os.getenv("DB_HOST","127.0.0.1"),port=int(os.getenv("DB_PORT","3306")),user=os.environ["DB_USER"],password=os.environ.get("DB_PASSWORD",""),database=os.getenv("DB_NAME","smartia_v2"),charset="utf8mb4",cursorclass=pymysql.cursors.DictCursor) as db:
            with db.cursor() as cursor:result=handle(cursor,request.method,route,payload,actor)
            db.commit()
        return JsonResponse(result,safe=not isinstance(result,(list,tuple)),status=201 if request.method=="POST" else 200)
    except (ValueError,KeyError,TypeError) as exc:return JsonResponse({"mensaje":str(exc)},status=400)
    except pymysql.IntegrityError:return JsonResponse({"mensaje":"Los datos ya existen o la referencia no es válida."},status=409)
    except pymysql.MySQLError:return JsonResponse({"mensaje":"No se pudo completar la operación en MariaDB."},status=503)
