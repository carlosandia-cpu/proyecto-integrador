import Revision from './Revision';
import { apiFetch } from './sesion';
import { useCallback, useEffect, useRef, useState } from 'react';
import { escolarApi } from './EscolarApi';
import ImagenEvaluacion from './ImagenEvaluacion';
import './FormularioDocente.css';
import './Evaluaciones.css';

function reloj(segundos) {
  if (segundos === null || segundos === undefined) return 'Sin límite';
  const n = Math.max(0, segundos);
  return `${String(Math.floor(n / 60)).padStart(2, '0')}:${String(n % 60).padStart(2, '0')}`;
}
export default function FormularioEstudiante({ autorizacion, evaluacion, volver, actualizarListado }) {
  const [datos, setDatos] = useState(null);
  const [seleccion, setSeleccion] = useState('');
  const [error, setError] = useState('');
  const [ocupado, setOcupado] = useState(false);
  const [segundoActual, setSegundoActual] = useState(Date.now());
  const [marca, setMarca] = useState(Date.now());
  const ultimoRef = useRef(0);
  const salidaManual = useRef(false);
  const id = evaluacion.idEvaluacion;
  const ruta = `/api/evaluaciones/estudiante/${id}`;
  const adoptar = useCallback(r => { setDatos(r); setMarca(Date.now()); setSeleccion(''); }, []);
  const consultar = useCallback(async () => {
    try { adoptar(await escolarApi(autorizacion, `${ruta}/estado`)); setError(''); }
    catch (ex) { setError(ex.message); }
  }, [autorizacion, ruta, adoptar]);
  useEffect(() => { consultar(); }, [consultar]);
  useEffect(() => { const i = setInterval(() => setSegundoActual(Date.now()), 1000); return () => clearInterval(i); }, []);
  const remaining = s => s === null || s === undefined ? null :
    Math.max(0, s - Math.floor((segundoActual - marca) / 1000));
  const total = datos ? remaining(datos.segundosTotal) : null;
  const tiempoLectura = datos ? remaining(datos.segundosLectura) : null;
  const pregunta = datos ? remaining(datos.segundosPregunta) : null;
  useEffect(() => {
    if (!datos || !['LECTURA', 'PREGUNTAS'].includes(datos.etapa)) return;
    if ((tiempoLectura === 0 || total === 0 || (datos.etapa === 'PREGUNTAS' && pregunta === 0)) && Date.now() - ultimoRef.current > 2000) {
      ultimoRef.current = Date.now(); consultar();
    }
  }, [datos, total, pregunta, tiempoLectura, consultar]);
  useEffect(() => {
    const revisar = () => {
      if (document.visibilityState === 'visible') consultar();
      else if (datos && ['LECTURA', 'PREGUNTAS'].includes(datos.etapa) && datos.restriccionSalida !== 'NINGUNA') {
        apiFetch(`${ruta}/penalizar?indice=${datos.indicePregunta}&etapa=${datos.etapa}`, {
          method: 'POST', headers: { Authorization: autorizacion }, keepalive: true,
        }).catch(() => {});
      }
    };
    document.addEventListener('visibilitychange', revisar);
    return () => document.removeEventListener('visibilitychange', revisar);
  }, [datos?.etapa, datos?.indicePregunta, datos?.restriccionSalida, autorizacion, ruta, consultar]);
  useEffect(() => {
    const advertir = evento => {
      if (salidaManual.current || !datos || !['LECTURA', 'PREGUNTAS'].includes(datos.etapa)) return;
      if (!window.confirm('Hay una evaluación activa: salir no detendrá el reloj. ¿Continuar?')) {
        evento.preventDefault(); return;
      }
      if (datos.restriccionSalida !== 'NINGUNA') {
        apiFetch(`${ruta}/penalizar?indice=${datos.indicePregunta}&etapa=${datos.etapa}`, {
          method: 'POST', headers: { Authorization: autorizacion }, keepalive: true,
        }).catch(() => {});
      }
    };
    window.addEventListener('smartia:antes-de-navegar', advertir);
    return () => window.removeEventListener('smartia:antes-de-navegar', advertir);
  }, [autorizacion, ruta, datos?.etapa, datos?.indicePregunta, datos?.restriccionSalida]);
  async function accion(sufijo, payload) {
    if (ocupado) return;
    setOcupado(true); setError('');
    try {
      const r = await escolarApi(autorizacion, `${ruta}/${sufijo}`, 'POST', payload);
      adoptar(r); if (r.etapa === 'FINALIZADA') await actualizarListado();
    } catch (ex) { setError(ex.message); await consultar(); }
    finally { setOcupado(false); }
  }
  async function salir() {
    if (datos && ['LECTURA','PREGUNTAS'].includes(datos.etapa)) {
      if (!window.confirm('Tu evaluación seguirá cronometrándose. ¿Salir de esta pantalla?')) return;
      if (datos.restriccionSalida !== 'NINGUNA') {
        try { await escolarApi(autorizacion, `${ruta}/penalizar?indice=${datos.indicePregunta}&etapa=${datos.etapa}`, 'POST'); }
        catch { /* El servidor conservará los límites de tiempo. */ }
      }
    }
    salidaManual.current = true;
    volver();
  }
  return <div className="esc-page"><header className="esc-header"><strong>Evaluación oficial</strong>
    <button onClick={salir}>← Volver a evaluaciones</button></header>
    <main className="esc-wrap"><span className="esc-eyebrow">EVALUACIÓN DEL DOCENTE</span>
      <h1>{datos?.titulo || evaluacion.titulo}</h1>
      <p className="esc-muted">{datos?.descripcion || 'Lee cuidadosamente cada pregunta. Las respuestas oficiales se califican en el servidor.'}</p>
      {error && <p className="esc-error" role="alert">{error}</p>}
      <section className="esc-card form-alumno">
        {!datos && !error && <p>Consultando la evaluación...</p>}
        {datos && <>
          {['LECTURA','PREGUNTAS'].includes(datos.etapa) && <div className="form-relojes">
            <span>Tiempo total: <b>{reloj(total)}</b></span>
            {datos.etapa === 'PREGUNTAS' && <span>Tiempo de pregunta: <b>{reloj(pregunta)}</b></span>}
            {['LECTURA','PREGUNTAS'].includes(datos.etapa) && <span>Pregunta {Math.min(datos.indicePregunta + 1, datos.totalPreguntas)} de {datos.totalPreguntas}</span>}
          </div>}
          {datos.etapa === 'PREGUNTAS' && <div className="ev-progreso" role="progressbar" aria-label="Preguntas respondidas" aria-valuemin={0} aria-valuemax={datos.totalPreguntas || 1} aria-valuenow={datos.indicePregunta}><div style={{width:`${Math.min(100,100 * datos.indicePregunta / (datos.totalPreguntas || 1))}%`}} /></div>}
          {datos.etapa === 'NO_INICIADA' && <div className="form-introduccion">
            <h2>¿Listo para comenzar?</h2>
            <p>Duración total: {datos.duracionMinutos ? `${datos.duracionMinutos} min` : 'sin límite'}. Tiempo por pregunta: {datos.tiempoPreguntaSegundos ? `${datos.tiempoPreguntaSegundos} s` : 'sin límite'}.</p>
            <p>Restricción de pestaña: {{ NINGUNA: 'sin penalización', PENALIZAR: 'pierdes la pregunta actual', FINALIZAR: 'se entrega la evaluación' }[datos.restriccionSalida]}.</p>
            <button className="esc-accion" disabled={ocupado} onClick={() => accion('iniciar')}>Comenzar evaluación</button>
          </div>}
          {datos.etapa === 'LECTURA' && <div className="form-lectura">
            <h2>Lectura inicial</h2>{tiempoLectura!==null && <p>Tiempo de lectura: {reloj(tiempoLectura)}</p>}<p className="esc-muted">Lee este contenido antes de responder. Cuando continúes, las preguntas comenzarán a contabilizarse.</p>
            {datos.idImagenLectura && <ImagenEvaluacion autorizacion={autorizacion} id={datos.idImagenLectura} />}
            {datos.lectura && <div className="esc-lectura">{datos.lectura}</div>}
            <button className="esc-accion" disabled={ocupado} onClick={() => accion('continuar')}>Comenzar preguntas</button>
          </div>}
          {datos.etapa === 'PREGUNTAS' && datos.pregunta && <div className="form-alumno-pregunta">
            <h2>{datos.pregunta.enunciado}</h2><p className="esc-muted">{datos.pregunta.puntos} puntos si respondes correctamente.</p>
            {datos.pregunta.idImagen && <ImagenEvaluacion autorizacion={autorizacion} id={datos.pregunta.idImagen} />}
            <div className="form-respuestas">
              {datos.pregunta.opciones.map(o => <label className="form-respuesta" key={o.idOpcion}>
                <input type="radio" name="respuesta-alumno" checked={String(seleccion) === String(o.idOpcion)} onChange={() => setSeleccion(o.idOpcion)} />
                <span>{o.texto}</span>
              </label>)}
            </div>
            <div className="form-actions smartia-acciones-pregunta">
              <button className="form-btn-secondary" disabled={ocupado} onClick={() => window.confirm('¿Entregar con las preguntas restantes sin responder?') && accion('finalizar')}>Finalizar ahora</button>
              <button className="form-btn-secondary" disabled={ocupado} onClick={() => accion('omitir')}>Omitir pregunta</button>
              <button className="esc-accion" disabled={ocupado || !seleccion} onClick={() => accion('responder', { idPregunta: datos.pregunta.idPregunta, idOpcion: Number(seleccion) })}>Responder y continuar</button>
            </div>
          </div>}
          {datos.etapa === 'FINALIZADA' && <div className="form-final">
            <h2>Evaluación finalizada</h2>
            <p>Tu evaluación ha quedado registrada.</p>
            <strong>{datos.resultado?.puntaje ?? 0} / {datos.resultado?.maximo ?? 0} puntos</strong>
            <p>Las respuestas no contestadas o penalizadas reciben 0 puntos.</p><div className="smartia-revision"><Revision tipo="evaluacion" id={id} auth={autorizacion}/></div>
            <button className="esc-accion" onClick={volver}>Regresar a evaluaciones</button>
          </div>}
        </>}
      </section>
    </main>
  </div>;
}
