import { useState } from 'react';
import Icono from '../Icono';
import Tema from '../Tema';
import './Layout.css';

export default function Layout({ usuario, destinos, actual, navegar, cerrarSesion, children }) {
  const [plegado, setPlegado] = useState(false);
  const [movilAbierto, setMovilAbierto] = useState(false);
  const titulo = destinos.find(d => d.id === actual)?.etiqueta || 'Inicio';
  const rol = { ESTUDIANTE: 'Estudiante', DOCENTE: 'Docente', ADMIN: 'Administrador' }[usuario.rol] || usuario.rol;

  function elegir(id) {
    navegar(id);
    setMovilAbierto(false);
  }

  return (
    <div className={'smartia-layout' + (plegado ? ' smartia-plegado' : '') + (movilAbierto ? ' smartia-movil-abierto' : '')}>
      <aside className="smartia-sidebar" aria-label="Menú principal">
        <div className="smartia-marca">
          <span className="marca-monograma">S</span>
          <span className="smartia-nombre">SmartIA</span>
          <button type="button" className="smartia-plegar" aria-label={plegado ? 'Expandir menú' : 'Plegar menú'} aria-expanded={!plegado} onClick={() => setPlegado(v => !v)}><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={plegado ? "m9 18 6-6-6-6" : "m15 18-6-6 6-6"}/></svg></button>
          <button type="button" className="smartia-cerrar-movil" aria-label="Cerrar menú" onClick={() => setMovilAbierto(false)}>×</button>
        </div>
        <nav className="smartia-menu" aria-label="Módulos">
          {destinos.map((d, i) => (
            <div key={d.id ?? 'INICIO'}>
              {d.grupo && d.grupo !== destinos[i - 1]?.grupo && <div className="smartia-grupo">{d.grupo}</div>}
              <button type="button" className={'smartia-enlace' + (actual === d.id ? ' activo' : '')}
                aria-current={actual === d.id ? 'page' : undefined} aria-label={d.etiqueta}
                title={d.etiqueta} onClick={() => elegir(d.id)}>
                <Icono nombre={d.icono} /><span>{d.etiqueta}</span>
              </button>
            </div>
          ))}
        </nav>
        <div className="smartia-sidebar-pie">Plataforma educativa inteligente</div>
      </aside>
      {movilAbierto && <button type="button" className="smartia-fondo-movil" aria-label="Cerrar menú" onClick={() => setMovilAbierto(false)} />}
      <div className="smartia-cuerpo">
        <header className="smartia-topbar">
          <div className="smartia-ruta">
            <button type="button" className="smartia-abrir-movil" aria-label="Abrir menú" aria-expanded={movilAbierto} onClick={() => setMovilAbierto(v => !v)}>☰</button>
            <span className="smartia-rol">{rol}</span><span aria-hidden="true">/</span><strong>{titulo}</strong>
          </div>
          <div className="smartia-cuenta">
            <Tema />
            <span className="smartia-avatar" aria-hidden="true">{usuario.nombre?.charAt(0)?.toUpperCase() || 'U'}</span>
            <span className="smartia-usuario">{usuario.nombre}</span>
            <button type="button" className="smartia-salir" onClick={cerrarSesion}>Cerrar sesión</button>
          </div>
        </header>
        <div className="smartia-contenido">{children}</div>
      </div>
    </div>
  );
}
