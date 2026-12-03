export function apiFetch(ruta, opciones = {}) {
  const headers = new Headers(opciones.headers);
  headers.delete('Authorization');
  const metodo = (opciones.method || 'GET').toUpperCase();
  if (!['GET','HEAD','OPTIONS'].includes(metodo)) {
    const token = document.cookie.split('; ').find(x => x.startsWith('csrftoken='))?.slice(10);
    if (token) headers.set('X-CSRFToken', token);
  }
  return fetch(ruta, { ...opciones, headers, credentials: 'same-origin' });
}
