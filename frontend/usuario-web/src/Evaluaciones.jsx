import { useCallback, useEffect, useState } from 'react';
import { escolarApi } from './EscolarApi';
import FormularioEstudiante from './FormularioEstudiante';
import Icono from './Icono';
import './Escolar.css';
import './Evaluaciones.css';

const entregada = ev => ev.entregada === true || Number(ev.entregada) === 1;
const formularioActivo = ev => ev.modoFormulario === true || Number(ev.modoFormulario) === 1;
const nota = ev => `${ev.puntaje ?? '—'} / ${ev.maximo ?? '—'}`;

export default function Evaluaciones({autorizacion, volver}) {
  const [evaluaciones, setEvaluaciones] = useState([]);
  const [actual, setActual] = useState(null);
  const [formulario, setFormulario] = useState(null);
  const [preguntas, setPreguntas] = useState([]);
  const [respuestas, setRespuestas] = useState({});
  const [resultado, setResultado] = useState(null);
  const [detalle, setDetalle] = useState(null);
  const [filtro, setFiltro] = useState('TODAS');
  const [buscar, setBuscar] = useState('');
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [confirmar, setConfirmar] = useState(false);
  const cargar = useCallback(async () => {
    setCargando(true);
    try { setEvaluaciones(await escolarApi(autorizacion, '/api/evaluaciones/estudiante')); setError(''); }
    catch (e) { setError(e.message); }
    finally { setCargando(false); }
  }, [autorizacion]);
  useEffect(() => { cargar(); }, [cargar]);

  async function abrir(ev) {
    setError(''); setDetalle(null);
    if (formularioActivo(ev)) { setFormulario(ev); return; }
    if (entregada(ev)) { setDetalle(ev); return; }
    setActual(ev); setResultado(null); setRespuestas({}); setPreguntas([]); setCargando(true);
    try { setPreguntas(await escolarApi(autorizacion, `/api/evaluaciones/estudiante/${ev.idEvaluacion}/preguntas`)); }
    catch (e) { setError(e.message); setActual(null); }
    finally { setCargando(false); }
  }
  async function entregar() {
    if (!actual || enviando) return;
    setConfirmar(false); setEnviando(true); setError('');
    try {
      const r = await escolarApi(autorizacion, `/api/evaluaciones/estudiante/${actual.idEvaluacion}/entregar`, 'POST', {
        respuestas: Object.entries(respuestas).map(([idPregunta,idOpcion]) => ({idPregunta:Number(idPregunta), idOpcion:Number(idOpcion)}))
      });
      setResultado(r); await cargar();
    } catch (e) { setError(e.message); }
    finally { setEnviando(false); }
  }
  function volverListado() { setActual(null); setResultado(null); setDetalle(null); setConfirmar(false); setError(''); cargar(); }
  if (formulario) return <FormularioEstudiante autorizacion={autorizacion} evaluacion={formulario}
    volver={() => { setFormulario(null); cargar(); }} actualizarListado={cargar} />;

  const pendientes = evaluaciones.filter(ev => !entregada(ev)).length;
  const completas = evaluaciones.length - pendientes;
  const visibles = evaluaciones.filter(ev => (filtro === 'TODAS' || (filtro === 'ENTREGADAS') === entregada(ev)) &&
    `${ev.titulo || ''} ${ev.area || ''} ${ev.nivel || ''}`.toLocaleLowerCase().includes(buscar.trim().toLocaleLowerCase()));
  const respondidas = Object.keys(respuestas).length;
  return <div className="esc-page evaluaciones-estudiante">
    <header className="esc-header"><strong>SmartIA · Evaluaciones</strong><button onClick={volver}>Volver a Inicio</button></header>
    <main className="esc-wrap">
      <span className="esc-eyebrow">EVALUACIONES OFICIALES</span><h1>Mis evaluaciones</h1>
      <p className="esc-muted">Consulta las pruebas de tus docentes. Tus calificaciones oficiales son independientes de las prácticas de KAIROS.</p>
      {error && <p className="esc-error" role="alert">{error}</p>}
      {!actual && !detalle && <>
        <div className="ev-resumen">
          <div><small>Asignadas</small><b>{evaluaciones.length}</b></div>
          <div><small>Pendientes</small><b>{pendientes}</b></div>
          <div><small>Entregadas</small><b>{completas}</b></div>
        </div>
        <section className="esc-card ev-listado">
          <div className="ev-listado-head"><h2>Mis pruebas</h2><label><span>Buscar evaluación</span><input value={buscar} onChange={e=>setBuscar(e.target.value)} placeholder="Título o materia" /></label></div>
          <div className="ev-filtros" aria-label="Filtrar evaluaciones">{[['TODAS','Todas'],['PENDIENTES','Pendientes'],['ENTREGADAS','Entregadas']].map(([id,t])=><button key={id} aria-pressed={filtro===id} onClick={()=>setFiltro(id)}>{t}</button>)}</div>
          {cargando ? <p role="status" className="esc-muted">Cargando evaluaciones...</p> : visibles.length === 0 ? <div className="ev-vacio"><Icono nombre="EVALUACIONES"/><p>{evaluaciones.length===0?'Todavía no tienes evaluaciones publicadas.':'No hay evaluaciones con este filtro.'}</p>{error&&<button className="ev-secundario" onClick={cargar}>Reintentar</button>}</div> : <div className="ev-lista">
            {visibles.map(ev=><article className="ev-item" key={ev.idEvaluacion}>
              <div className="ev-icon"><Icono nombre="EVALUACIONES"/></div>
              <div className="ev-item-text"><strong>{ev.titulo}</strong><small>{ev.area} · {ev.nivel} {ev.grado}.º {ev.letra} · {ev.anio}</small><span className={`ev-estado ${entregada(ev)?'entregada':''}`}>{entregada(ev)?'Entregada':'Pendiente'}</span></div>
              {entregada(ev) && <div className="ev-nota"><small>Calificación</small><b>{nota(ev)}</b></div>}
              <button className={entregada(ev)?'ev-secundario':'esc-accion'} onClick={()=>abrir(ev)}>{entregada(ev)?'Ver resultados':'Abrir evaluación'}</button>
            </article>)}
          </div>}
        </section>
      </>}
      {detalle && <section className="esc-card ev-detalle"><h2>{detalle.titulo}</h2><p className="esc-muted">{detalle.area} · {detalle.nivel} {detalle.grado}.º {detalle.letra}</p><span className="ev-estado entregada">Entregada</span><div className="ev-nota"><small>Calificación oficial</small><b>{nota(detalle)}</b></div><p>Esta evaluación ya fue entregada. No puedes volver a responderla.</p><p className="esc-muted">El detalle de respuestas de las evaluaciones antiguas no está disponible en esta vista.</p><button className="ev-secundario" onClick={volverListado}>Volver a evaluaciones</button></section>}
      {actual && <section className="esc-card ev-detalle"><h2>{actual.titulo}</h2>
        <p className="esc-muted">{actual.instrucciones || 'Lee cada pregunta y elige una respuesta. Las no respondidas valen 0 puntos.'}</p>
        {resultado ? <><div className="ev-resumen"><div><small>Puntaje oficial</small><b>{nota(resultado)}</b></div><div><small>Aciertos</small><b>{resultado.correctas} / {resultado.total}</b></div><div><small>Porcentaje</small><b>{resultado.porcentaje}%</b></div></div><p role="status">Evaluación entregada correctamente.</p><button className="esc-accion" onClick={volverListado}>Volver a evaluaciones</button></> : cargando ? <p role="status">Cargando preguntas...</p> : <form className="esc-eval-form" onSubmit={e=>{e.preventDefault();setConfirmar(true);}}>
          <p className="esc-muted">Respondidas: {respondidas} de {preguntas.length}</p>
          {preguntas.map((p,i)=><fieldset className="esc-eval-pregunta" key={p.idPregunta}><legend><b>Pregunta {i+1}: </b>{p.enunciado} <small>({p.puntos} puntos)</small></legend>{p.contenidoLectura && <p className="esc-lectura">{p.contenidoLectura}</p>}{p.opciones.map(o=><label key={o.idOpcion} className="esc-eval-opcion"><input type="radio" name={'pregunta-'+p.idPregunta} checked={String(respuestas[p.idPregunta]||'')===String(o.idOpcion)} onChange={()=>setRespuestas(prev=>({...prev,[p.idPregunta]:o.idOpcion}))}/>{o.texto}</label>)}</fieldset>)}
          <div className="ev-acciones"><button type="button" className="ev-secundario" disabled={enviando} onClick={()=>{if(!respondidas || window.confirm('¿Volver sin entregar tus respuestas?'))volverListado();}}>Volver al listado</button><button className="esc-accion" disabled={enviando||preguntas.length===0}>{enviando?'Entregando...':'Entregar evaluación'}</button></div>
        </form>}
      </section>}
      {confirmar && <div className="ev-modal-fondo" onKeyDown={e=>{if(e.key==='Escape')setConfirmar(false);}}><section className="ev-modal" role="dialog" aria-modal="true" aria-labelledby="ev-confirmar-titulo"><h2 id="ev-confirmar-titulo">¿Entregar evaluación?</h2><p>Has respondido {respondidas} de {preguntas.length} preguntas. Las restantes recibirán cero puntos. No podrás modificar tus respuestas después de entregar.</p><div className="ev-acciones"><button autoFocus className="ev-secundario" onClick={()=>setConfirmar(false)}>Seguir respondiendo</button><button className="esc-accion" onClick={entregar}>Entregar ahora</button></div></section></div>}
    </main>
  </div>;
}
