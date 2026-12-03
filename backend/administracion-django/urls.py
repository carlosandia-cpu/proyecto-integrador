import base64
import json
import os
from http.client import HTTPConnection
from django.http import JsonResponse,HttpResponse
from django.urls import path,re_path
from django.views.decorators.csrf import ensure_csrf_cookie
from django.views.decorators.http import require_GET,require_POST
from gestion import administrar
from imagenes_practica import obtener_imagen
from concursos_web import consultar as consultar_concurso
from refuerzo_web import atender as atender_refuerzo
from kairos_practica import atender as atender_kairos_ia

def spring(method, path, auth, data=None, content_type="application/json"):
    # Destino fijo del servicio de usuario. El cliente solo selecciona rutas API locales.
    c=HTTPConnection("127.0.0.1",int(os.getenv("SPRING_PORT","8081")),timeout=180)
    try:
        headers={"Content-Type":content_type,"Accept":"*/*"}
        if auth:headers["Authorization"]=auth
        c.request(method,path,data,headers)
        r=c.getresponse()
        return HttpResponse(r.read(),status=r.status,content_type=r.getheader("Content-Type","application/json"))
    except (OSError,TimeoutError):
        return JsonResponse({"mensaje":"Spring Boot no está disponible."},status=503)
    finally:
        c.close()

@require_GET
@ensure_csrf_cookie
def session(request):
    auth=request.session.get("auth")
    if not auth:return JsonResponse({"usuario":None})
    return spring("GET","/api/usuarios/me",auth)

@require_POST
def login(request):
    try:
        data=json.loads(request.body)
        raw=data["correo"].strip()+":"+data["clave"]
        auth="Basic "+base64.b64encode(raw.encode()).decode()
    except (ValueError,KeyError,TypeError,AttributeError):
        return JsonResponse({"mensaje":"Correo y contraseña requeridos."},status=400)
    result=spring("GET","/api/usuarios/me",auth)
    if result.status_code==200:
        request.session.flush()
        request.session["auth"]=auth
    return result

@require_POST
def registro(request):
    if request.content_type != "application/json":
        return JsonResponse({"mensaje":"Formato JSON requerido."},status=415)
    if len(request.body)>8192:
        return JsonResponse({"mensaje":"Solicitud demasiado grande."},status=413)
    return spring("POST","/api/usuarios/registro",None,request.body)

@require_POST
def logout(request):
    request.session.flush()
    return JsonResponse({"estado":"CERRADA"})

def api(request,route):
    auth=request.session.get("auth")
    if not auth:return JsonResponse({"mensaje":"Inicia sesión."},status=401)
    if route.startswith("kairos-ia/"):
        profile=spring("GET","/api/usuarios/me",auth)
        if profile.status_code!=200:return profile
        return atender_kairos_ia(request,route[len("kairos-ia/"):],json.loads(profile.content))
    if route.startswith("refuerzo-web/"):
        profile=spring("GET","/api/usuarios/me",auth)
        if profile.status_code!=200:return profile
        return atender_refuerzo(request,route[13:],json.loads(profile.content))
    if route.startswith("concursos-web/"):
        if request.method != "GET":return JsonResponse({"mensaje":"Método no permitido."},status=405)
        profile=spring("GET","/api/usuarios/me",auth)
        if profile.status_code!=200:return profile
        return consultar_concurso(route,json.loads(profile.content))
    if route.startswith("practicas-imagenes/"):
        if request.method != "GET":return JsonResponse({"mensaje":"Método no permitido."},status=405)
        partes=route.split("/")
        if len(partes)!=3 or partes[1] not in ("pregunta","lectura","concurso") or not partes[2].isdigit() or len(partes[2])>19:
            return JsonResponse({"mensaje":"Imagen inválida."},status=404)
        profile=spring("GET","/api/usuarios/me",auth)
        if profile.status_code!=200:return profile
        user=json.loads(profile.content)
        if user["rol"] not in ("ADMIN","ESTUDIANTE","DOCENTE"):
            return JsonResponse({"mensaje":"Acceso no permitido."},status=403)
        return obtener_imagen(partes[1],int(partes[2]),user["rol"]=="ADMIN")
    if route.startswith("admin/"):
        # Verificar el rol y estado actuales incluso si se desactivó la cuenta con una sesión abierta.
        profile=spring("GET","/api/usuarios/me",auth)
        if profile.status_code!=200:return profile
        user=json.loads(profile.content)
        if user["rol"]!="ADMIN":return JsonResponse({"mensaje":"Acceso reservado al administrador."},status=403)
        return administrar(request,route[6:],user["idUsuario"])
    return spring(request.method,request.get_full_path(),auth,request.body or None,request.headers.get("Content-Type","application/json"))

urlpatterns=[path("sesion",session),path("sesion/ingresar",login),path("sesion/salir",logout),path("sesion/registro",registro),re_path(r"^api/(?P<route>[a-zA-Z0-9_/-]+)$",api)]

# El paquete de exposición incluye el build de Vite y se sirve en el mismo origen.
from pathlib import Path
from django.views.static import serve
web_dist=Path(__file__).resolve().parents[2]/"frontend"/"usuario-web"/"dist"
urlpatterns += [path("",lambda request:serve(request,"index.html",document_root=web_dist)),
                re_path(r"^(?P<path>assets/[A-Za-z0-9_./-]+|favicon\.svg|icons\.svg)$",serve,{"document_root":web_dist})]
