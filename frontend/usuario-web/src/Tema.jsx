import { useSyncExternalStore } from 'react';

const CLAVE = 'smartia.tema';
const EVENTO = 'smartia:tema';
function leerTema() { return document.documentElement.dataset.tema === 'oscuro' ? 'oscuro' : 'claro'; }
function aplicarTema(tema) { document.documentElement.dataset.tema = tema === 'oscuro' ? 'oscuro' : 'claro'; }
export function inicializarTema() {
  try { aplicarTema(localStorage.getItem(CLAVE)); } catch { aplicarTema('claro'); }
  window.addEventListener('storage', (e) => {
    if (e.key === CLAVE || e.key === null) {
      aplicarTema(e.newValue);
      window.dispatchEvent(new Event(EVENTO));
    }
  });
}
function suscribir(callback) {
  window.addEventListener(EVENTO, callback);
  return () => window.removeEventListener(EVENTO, callback);
}
export default function Tema() {
  const oscuro = useSyncExternalStore(suscribir, leerTema) === 'oscuro';
  function alternar() {
    const siguiente = oscuro ? 'claro' : 'oscuro';
    aplicarTema(siguiente);
    try { localStorage.setItem(CLAVE, siguiente); } catch { /* La selección sigue activa en la pestaña. */ }
    window.dispatchEvent(new Event(EVENTO));
  }
  return <button className="smartia-tema" type="button" onClick={alternar} aria-label={oscuro ? 'Activar modo claro' : 'Activar modo oscuro'} title={oscuro ? 'Activar modo claro' : 'Activar modo oscuro'}>
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{oscuro ? <><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/></> : <path d="M20.5 14.4A8.8 8.8 0 0 1 9.6 3.5a9 9 0 1 0 10.9 10.9Z"/>}</svg>
    <span>{oscuro ? 'Modo claro' : 'Modo oscuro'}</span>
  </button>;
}
