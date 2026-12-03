import { apiFetch } from './sesion';
const BASE = '';

export async function escolarApi(auth, ruta, metodo = 'GET', body = undefined, signal = undefined) {
  const opciones = {
    method: metodo,
    signal,
    headers: { Authorization: auth, Accept: 'application/json' },
  };
  if (body !== undefined) {
    opciones.headers['Content-Type'] = 'application/json';
    opciones.body = JSON.stringify(body);
  }
  const r = await apiFetch(`${BASE}${ruta}`, opciones);
  if (!r.ok) {
    let mensaje = `Error HTTP ${r.status}`;
    try {
      const data = await r.json();
      mensaje = data.mensaje || data.message || data.detail || data.error || mensaje;
    } catch { /* algunas respuestas 403 no contienen JSON */ }
    if (r.status === 403) mensaje = 'No tienes permiso para realizar esta acción.';
    if (r.status === 401) mensaje = 'Tu sesión no es válida. Vuelve a iniciar sesión.';
    throw new Error(mensaje);
  }
  if (r.status === 204) return null;
  return r.json();
}

export async function subirImagenEvaluacion(auth, archivo) {
  const form = new FormData();
  form.append('archivo', archivo);
  const r = await apiFetch(`${BASE}/api/evaluaciones/docente/imagenes`, {
    method: 'POST', headers: { Authorization: auth }, body: form,
  });
  if (!r.ok) throw new Error(`No se pudo subir la imagen (HTTP ${r.status}). Usa PNG/JPEG/WebP de hasta 2 MB.`);
  return r.json();
}

export async function cargarImagenEvaluacion(auth, id, signal) {
  const r = await apiFetch(`${BASE}/api/evaluaciones/imagenes/${id}`, {
    headers: { Authorization: auth }, signal,
  });
  if (!r.ok) throw new Error(`No se pudo abrir la imagen (HTTP ${r.status}).`);
  return URL.createObjectURL(await r.blob());
}
