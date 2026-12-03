import {reparto,totalPuntos} from './Puntaje20';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { escolarApi, subirImagenEvaluacion } from './EscolarApi';
import './FormularioDocente.css';

let secuencia = 0;
function preguntaVacia() {
  return { localId: ++secuencia, enunciado: '', puntos: 10, idImagen: null, imagenPreview: '',
    opciones: [{ texto: '', correcta: true }, { texto: '', correcta: false }] };
}
const inicial = () => ({ manual:false, idSeccion: '', idArea: '', idTema: '', titulo: '', descripcion: '',
  accionVencimiento:'AVANZAR', segundosLectura:'', duracionMinutos: '', tiempoPreguntaSegundos: '', restriccionSalida: 'NINGUNA',
  lectura: '', idImagenLectura: null, imagenLecturaPreview: '', preguntas: [preguntaVacia()] });

function EntradaImagen({ subida, imagenPreview, etiqueta }) {
  return <div className="form-imagen-campo">
    <span>{etiqueta}</span>
    <input type="file" accept="image/png,image/jpeg,image/webp" onChange={subida} aria-label={etiqueta} />
    {imagenPreview && <img src={imagenPreview} className="esc-form-image" alt="Vista previa de la imagen adjunta" />}
  </div>;
}

export default function FormularioDocente({ autorizacion, secciones, modo = "crear", abrirCreador }) {
  const [datos, setDatos] = useState(inicial);
  const [temas, setTemas] = useState([]);
  const [areas, setAreas] = useState([]);
  const [evaluaciones, setEvaluaciones] = useState([]);
  const [resultados, setResultados] = useState(null);
  const [seleccionada, setSeleccionada] = useState(null);
  const [error, setError] = useState('');
  const [aviso, setAviso] = useState('');
  const [ocupado, setOcupado] = useState(false);
  const [vistaPrevia, setVistaPrevia] = useState(false);
  const [buscar, setBuscar] = useState('');
  const [estado, setEstado] = useState('todos');
  const turnoResultados = useRef(0);

  const refrescar = useCallback(async () => {
    try {
      const [catalogoTemas, registros, materias] = await Promise.all([
        escolarApi(autorizacion, '/api/evaluaciones/docente/temas'),
        escolarApi(autorizacion, '/api/evaluaciones/docente'),
        escolarApi(autorizacion, '/api/areas'),
      ]);
      setTemas(catalogoTemas); setEvaluaciones(registros); setAreas(materias);
    } catch (e) { setError(e.message); }
  }, [autorizacion]);
  useEffect(() => { refrescar(); }, [refrescar, modo]);

  const seleccion = secciones.find(s => String(s.idSeccion) === String(datos.idSeccion));
  const materias = useMemo(() => {
    if (!seleccion) return [];
    const permitidas = (seleccion.materias || '').split(',').map(x => x.trim());
    return areas.filter(a => permitidas.includes(a.nombre)).map(a => [a.idArea, a.nombre]);
  }, [seleccion, areas]);
  const areaActual = areas.find(p => String(p.idArea) === String(datos.idArea))?.nombre || '';
  const esLectura = areaActual.toLowerCase().includes('lect');
  const cambiar = (campo, valor) => setDatos(p => ({ ...p, [campo]: valor }));
  const cambiarPregunta = (id, campo, valor) => setDatos(p => ({ ...p,
    preguntas: p.preguntas.map(q => q.localId === id ? { ...q, [campo]: valor } : q),
  }));
  const cambiarOpcion = (id, indice, campo, valor) => setDatos(p => ({ ...p,
    preguntas: p.preguntas.map(q => q.localId !== id ? q : ({ ...q,
      opciones: q.opciones.map((o, i) => ({ ...o,
        ...(i === indice ? { [campo]: valor } : campo === 'correcta' ? { correcta: false } : {}),
      })),
    })),
  }));
  const nuevaOpcion = id => setDatos(p => ({ ...p, preguntas: p.preguntas.map(q =>
    q.localId === id && q.opciones.length < 8 ? { ...q, opciones: [...q.opciones, { texto: '', correcta: false }] } : q),
  }));
  const eliminarOpcion = (id, indice) => setDatos(p => ({ ...p, preguntas: p.preguntas.map(q => {
    if (q.localId !== id || q.opciones.length <= 2) return q;
    const opciones = q.opciones.filter((_, i) => i !== indice);
    if (!opciones.some(o => o.correcta)) opciones[0] = { ...opciones[0], correcta: true };
    return { ...q, opciones };
  }) }));
  const mover = (id, paso) => setDatos(p => {
    const preguntas = [...p.preguntas]; const desde = preguntas.findIndex(q => q.localId === id);
    const hasta = desde + paso;
    if (desde < 0 || hasta < 0 || hasta >= preguntas.length) return p;
    [preguntas[desde], preguntas[hasta]] = [preguntas[hasta], preguntas[desde]];
    return { ...p, preguntas };
  });
  const subirImagen = async (e, preguntaId = null) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.size > 2_000_000 || !['image/png', 'image/jpeg', 'image/webp'].includes(file.type)) {
      setError('La imagen debe ser PNG, JPEG o WebP y ocupar menos de 2 MB.'); return;
    }
    setOcupado(true); setError('');
    try {
      const respuesta = await subirImagenEvaluacion(autorizacion, file);
      const preview = URL.createObjectURL(file);
      if (preguntaId === null) setDatos(p => ({ ...p, idImagenLectura: respuesta.idImagen, imagenLecturaPreview: preview }));
      else setDatos(p => ({ ...p, preguntas: p.preguntas.map(q => q.localId === preguntaId ?
        { ...q, idImagen: respuesta.idImagen, imagenPreview: preview } : q) }));
    } catch (ex) { setError(ex.message); } finally { setOcupado(false); }
  };
  const preguntas=datos.preguntas.map((q,i)=>({...q,puntos:datos.manual?q.puntos:reparto(datos.preguntas.length,i)}));
  const total=totalPuntos(preguntas);
  const temasMateria=temas.filter(t=>String(t.idArea)===String(datos.idArea));
  const problemas=[];
  if(!datos.idSeccion) problemas.push('Selecciona una sección.');
  if(!datos.idArea) problemas.push('Selecciona una materia.');
  if(!temasMateria.some(t=>String(t.idTema)===String(datos.idTema))) problemas.push('Selecciona el tema general.');
  if(datos.titulo.trim().length<4) problemas.push('Escribe un título de al menos 4 caracteres.');
  if(!preguntas.length||preguntas.length>20) problemas.push('Incluye entre 1 y 20 preguntas.');
  if(total!==20) problemas.push(total<20?`Faltan ${20-total} puntos.`:`Excede por ${total-20} puntos.`);
  preguntas.forEach((q,i)=>{
    if(!q.enunciado.trim()) problemas.push(`Pregunta ${i+1}: falta el enunciado.`);
    if(!Number.isInteger(Number(q.puntos))||Number(q.puntos)<1||Number(q.puntos)>20) problemas.push(`Pregunta ${i+1}: asigna de 1 a 20 puntos enteros.`);
    if(q.opciones.some(o=>!o.texto.trim())||new Set(q.opciones.map(o=>o.texto.trim().toLowerCase())).size!==q.opciones.length) problemas.push(`Pregunta ${i+1}: completa las opciones sin repetirlas.`);
    if(q.opciones.filter(o=>o.correcta).length!==1) problemas.push(`Pregunta ${i+1}: marca una respuesta correcta.`);
  });
  const rango=(v,min,max)=>v===''||(Number.isInteger(Number(v))&&Number(v)>=min&&Number(v)<=max);
  if(!rango(datos.duracionMinutos,1,180)) problemas.push('Duración total: entre 1 y 180 minutos.');
  if(!rango(datos.tiempoPreguntaSegundos,10,600)) problemas.push('Tiempo por pregunta: entre 10 y 600 segundos.');
  if(esLectura&&!rango(datos.segundosLectura,10,3600)) problemas.push('Tiempo de lectura: entre 10 y 3600 segundos.');
  const valida=problemas.length===0;
  async function publicar(e) {
    e.preventDefault(); if (ocupado) return;
    if(!valida){setError('Revisa los campos indicados junto al botón de publicación.');return;}
    setOcupado(true); setError(''); setAviso('');
    try {
      const respuesta = await escolarApi(autorizacion, '/api/evaluaciones/docente/formulario', 'POST', {
        idSeccion: Number(datos.idSeccion), idArea: Number(datos.idArea), idTema: Number(datos.idTema), titulo: datos.titulo,
        descripcion: datos.descripcion,
        duracionMinutos: datos.duracionMinutos === '' ? null : Number(datos.duracionMinutos),
        tiempoPreguntaSegundos: datos.tiempoPreguntaSegundos === '' ? null : Number(datos.tiempoPreguntaSegundos),
        accionVencimiento: datos.accionVencimiento, segundosLectura: esLectura && datos.segundosLectura ? Number(datos.segundosLectura) : null,
        restriccionSalida: datos.restriccionSalida,
        lectura: esLectura ? datos.lectura : '',
        idImagenLectura: esLectura ? datos.idImagenLectura : null,
        preguntas: preguntas.map(q => ({ enunciado: q.enunciado, puntos: Number(q.puntos),
          idImagen: q.idImagen, opciones: q.opciones.map(o => ({ texto: o.texto, correcta: o.correcta })) })),
        preguntasBanco: [],
      });
      setAviso(`Evaluación "${respuesta.titulo}" publicada con ${respuesta.preguntas} preguntas.`);
      setDatos(inicial()); setVistaPrevia(false); await refrescar();
    } catch (ex) { setError(ex.message); } finally { setOcupado(false); }
  }
  async function verResultados(ev) {
    const turno=++turnoResultados.current;setSeleccionada(ev); setResultados(null); setError('');
    try { const r=await escolarApi(autorizacion, `/api/evaluaciones/docente/${ev.idEvaluacion}/resultados`);if(turno===turnoResultados.current)setResultados(r); }
    catch (ex) { if(turno===turnoResultados.current)setError(ex.message); }
  }

  return <section className="esc-card form-builder">
    {modo==='crear'&&<div className="form-builder-title">
      <div><span className="esc-eyebrow">CREADOR DE EVALUACIONES</span><h2>Diseña tu evaluación</h2>
        <p className="esc-muted">Crea preguntas como en un formulario, incorpora imágenes y configura las reglas antes de publicar.</p></div>
      <button type="button" className="form-btn-secondary" onClick={() => setVistaPrevia(v => !v)}>{vistaPrevia ? 'Cerrar vista previa' : 'Vista previa'}</button>
    </div>}
    {error && <p className="esc-error" role="alert">{error}</p>}
    {aviso && <p className="esc-ok" role="status">{aviso}</p>}
    <form onSubmit={publicar} noValidate className="esc-fields" style={{display:modo==='crear'?undefined:'none'}}>
      <div className="form-builder-section">
        <h3>1. Datos de la evaluación</h3>
        <div className="esc-cols">
          <label>Sección<select required value={datos.idSeccion} onChange={e => setDatos(p => ({ ...p, idSeccion: e.target.value, idArea: '', idTema: '' }))}>
            <option value="">Selecciona sección</option>
            {secciones.map(s => <option key={s.idSeccion} value={s.idSeccion}>{s.institucion} · {s.nivel} {s.grado}.º {s.letra} ({s.anio})</option>)}
          </select></label>
          <label>Materia<select required value={datos.idArea} onChange={e => setDatos(p => ({ ...p, idArea: e.target.value, idTema: '' }))}>
            <option value="">Selecciona materia</option>{materias.map(([id, nombre]) => <option key={id} value={id}>{nombre}</option>)}
          </select></label>
        </div>
        <label>Tema general<select required disabled={!datos.idArea} value={datos.idTema} onChange={e=>cambiar('idTema',e.target.value)}><option value="">Selecciona tema</option>{temasMateria.map(t=><option key={t.idTema} value={t.idTema}>{t.nombre}</option>)}</select></label>
        {datos.idArea&&!temasMateria.length&&<p className="esc-muted">No hay temas disponibles para esta materia. Consulta al administrador.</p>}
        <label>Título<input minLength={4} maxLength={180} required placeholder="Ejemplo: Evaluación de Matemáticas - Unidad 1" value={datos.titulo} onChange={e => cambiar('titulo', e.target.value)} /></label>
        <label>Descripción opcional<textarea rows={2} maxLength={3000} placeholder="Qué se evaluará y recomendaciones generales para el alumno" value={datos.descripcion} onChange={e => cambiar('descripcion', e.target.value)} /></label>
      </div>
      <div className="form-builder-section">
        <h3>2. Configuración e instrucciones de la prueba</h3>
        <p className="esc-muted">Estas condiciones se guardan en el servidor. El tiempo se inicia cuando el estudiante empieza la evaluación.</p>
        <div className="esc-cols">
          <label>Duración total<select value={datos.duracionMinutos === '' ? 'NO' : 'SI'} onChange={e => cambiar('duracionMinutos', e.target.value === 'NO' ? '' : 15)}>
            <option value="NO">Sin límite de tiempo total</option><option value="SI">Cronometrada</option>
          </select></label>
          {datos.duracionMinutos !== '' && <label>Minutos totales<input type="number" min="1" max="180" required value={datos.duracionMinutos} onChange={e => cambiar('duracionMinutos', e.target.value)} /></label>}
          <label>Tiempo por pregunta<select value={datos.tiempoPreguntaSegundos === '' ? 'NO' : 'SI'} onChange={e => cambiar('tiempoPreguntaSegundos', e.target.value === 'NO' ? '' : 60)}>
            <option value="NO">Sin límite por pregunta</option><option value="SI">Cronometrar cada pregunta</option>
          </select></label>
          {datos.tiempoPreguntaSegundos !== '' && <label>Segundos por pregunta<input type="number" min="10" max="600" required value={datos.tiempoPreguntaSegundos} onChange={e => cambiar('tiempoPreguntaSegundos', e.target.value)} /></label>}
        </div>
        {datos.tiempoPreguntaSegundos!=='' && <label>Al vencer una pregunta<select value={datos.accionVencimiento} onChange={e=>cambiar('accionVencimiento',e.target.value)}><option value="AVANZAR">Cero puntos y avanzar</option><option value="FINALIZAR">Finalizar la evaluación</option></select></label>}
        <label>Restricciones por cambio de pestaña<select value={datos.restriccionSalida} onChange={e => cambiar('restriccionSalida', e.target.value)}>
          <option value="NINGUNA">Sin penalización</option>
          <option value="PENALIZAR">Penalizar pregunta activa con 0 puntos</option>
          <option value="FINALIZAR">Finalizar la evaluación</option>
        </select></label>
        <p className="form-note">La detección de cambio de pestaña funciona como advertencia y control del navegador; no constituye un sistema infalible contra trampas.</p>
      </div>
      {esLectura && <div className="form-builder-section">
        <h3>3. Lectura antes de las preguntas</h3>
        <p className="esc-muted">El estudiante verá este texto antes de comenzar las preguntas. Puedes añadir una imagen.</p>
        <label>Tiempo de lectura en segundos (opcional)<input type="number" min="10" max="3600" value={datos.segundosLectura} onChange={e=>cambiar('segundosLectura',e.target.value)} /></label>
        <label>Texto de lectura<textarea rows={7} maxLength={20000} placeholder="Pega aquí el texto que deben leer..." value={datos.lectura} onChange={e => cambiar('lectura', e.target.value)} /></label>
        <EntradaImagen etiqueta="Imagen de la lectura (opcional)" subida={e => subirImagen(e)} imagenPreview={datos.imagenLecturaPreview} />
      </div>}
      <div className="form-builder-section">
        <h3>{esLectura ? '4.' : '3.'} Preguntas y respuestas</h3>
        <div className="form-score-mode"><strong>Distribución de puntos</strong><div className="form-buttons" role="group" aria-label="Distribución de puntos">{[[false,'Distribuir automáticamente'],[true,'Asignar puntos manualmente']].map(([v,label])=><button key={label} type="button" className="form-btn-secondary" aria-pressed={datos.manual===v} onClick={()=>setDatos(p=>({...p,manual:v,preguntas:p.preguntas.map((q,i)=>({...q,puntos:p.manual?q.puntos:reparto(p.preguntas.length,i)}))}))}>{label}{datos.manual===v?' ✓':''}</button>)}</div><p role="status" className={total===20?'esc-ok':'esc-error'}>Total: {total} / 20 puntos · {total===20?'Puntaje completo':total<20?`Faltan ${20-total} puntos`:`Excede por ${total-20} puntos`}</p></div>
        {preguntas.map((q, i) => <div className="form-question" key={q.localId}>
          <div className="form-question-head"><strong>Pregunta {i + 1}</strong><div className="form-buttons">
            <button type="button" className="form-btn-secondary" disabled={i === 0} onClick={() => mover(q.localId, -1)} aria-label={`Subir pregunta ${i + 1}`}>↑</button>
            <button type="button" className="form-btn-secondary" disabled={i === datos.preguntas.length - 1} onClick={() => mover(q.localId, 1)} aria-label={`Bajar pregunta ${i + 1}`}>↓</button>
            <button type="button" className="form-btn-secondary" disabled={preguntas.length<=1} onClick={() => setDatos(p => ({ ...p, preguntas: p.preguntas.filter(x => x.localId !== q.localId) }))}>Eliminar</button>
          </div></div>
          <label>Enunciado<textarea rows={2} maxLength={3000} required placeholder="Escribe la pregunta..." value={q.enunciado} onChange={e => cambiarPregunta(q.localId, 'enunciado', e.target.value)} /></label>
          <EntradaImagen etiqueta="Agregar imagen a esta pregunta (opcional)" subida={e => subirImagen(e, q.localId)} imagenPreview={q.imagenPreview} />
          <div className="form-opciones">
            <strong>Opciones de respuesta</strong><small>Marca el círculo de la respuesta correcta. Puedes agregar entre 2 y 8 opciones.</small>
            {q.opciones.map((o, j) => <div className="form-opcion" key={j}>
              <input type="radio" name={`correcta-${q.localId}`} checked={o.correcta} onChange={() => cambiarOpcion(q.localId, j, 'correcta', true)} aria-label={`Marcar opción ${j + 1} como correcta`} />
              <input aria-label={`Texto de la opción ${j + 1}`} required maxLength={600} placeholder={`Opción ${j + 1}`} value={o.texto} onChange={e => cambiarOpcion(q.localId, j, 'texto', e.target.value)} />
              <button type="button" className="form-btn-secondary" disabled={q.opciones.length <= 2} onClick={() => eliminarOpcion(q.localId, j)} aria-label={`Eliminar opción ${j + 1}`}>✕</button>
            </div>)}
            <button type="button" className="form-btn-secondary" disabled={q.opciones.length >= 8} onClick={() => nuevaOpcion(q.localId)}>+ Agregar opción</button>
          </div>
          <label className="form-puntos">Puntos por respuesta correcta<input type="number" min="1" max="20" readOnly={!datos.manual} required value={q.puntos} onChange={e => cambiarPregunta(q.localId, 'puntos', e.target.value)} /></label>
        </div>)}
        <button type="button" className="form-btn-secondary" disabled={preguntas.length>=20} onClick={()=>setDatos(p=>({...p,preguntas:[...p.preguntas,preguntaVacia()]}))}>+ Agregar pregunta</button>
      </div>
      {vistaPrevia && <div className="form-builder-section form-preview"><h3>Vista previa para el estudiante</h3>
        <h2>{datos.titulo || 'Título de la evaluación'}</h2><p>{datos.descripcion}</p><p>Tema: {temasMateria.find(t=>String(t.idTema)===String(datos.idTema))?.nombre||'Sin seleccionar'} · {total}/20 puntos</p>
        <p>Duración total: {datos.duracionMinutos || 'Sin límite'} {datos.duracionMinutos && 'min'} · Tiempo por pregunta: {datos.tiempoPreguntaSegundos || 'Sin límite'}</p>
        {esLectura && datos.lectura && <blockquote>{datos.lectura}</blockquote>}
        {preguntas.map((q, i) => <div key={q.localId} className="form-question"><b>{i + 1}. {q.enunciado || '(Enunciado pendiente)'} · {q.puntos} puntos</b>
          {q.imagenPreview && <img src={q.imagenPreview} className="esc-form-image" alt="Imagen de la pregunta" />}
          {q.opciones.map((o, j) => <p key={j}>◯ {o.texto || `(Opción ${j + 1})`}</p>)}
        </div>)}
      </div>}
      {!valida&&<div className="esc-error" role="status"><strong>Antes de publicar:</strong><ul>{problemas.map(p=><li key={p}>{p}</li>)}</ul></div>}
      <button className="form-publicar" type="submit" disabled={!valida || ocupado}>{ocupado ? 'Guardando...' : 'Publicar evaluación oficial'}</button>
    </form>
    {modo==='lista'&&<><div className="docente-lista-cabecera"><div><h2>Evaluaciones registradas</h2><p className="esc-muted">{evaluaciones.length} evaluación(es)</p></div><div className="docente-acciones"><button type="button" className="docente-secundario" onClick={refrescar}>Actualizar</button><button type="button" className="docente-primario" onClick={abrirCreador}>+ Nueva evaluación</button></div></div>
    <div className="docente-filtros"><label className="docente-campo">Buscar evaluación<input type="search" value={buscar} onChange={e=>setBuscar(e.target.value)} placeholder="Título, materia o colegio"/></label><label className="docente-campo">Estado<select value={estado} onChange={e=>setEstado(e.target.value)}><option value="todos">Todas</option><option value="publicada">Publicadas</option><option value="retirada">Retiradas</option></select></label></div>
    {evaluaciones.filter(ev=>(estado==='todos'||Boolean(ev.publicada)===(estado==='publicada'))&&`${ev.titulo} ${ev.area} ${ev.institucion}`.toLocaleLowerCase().includes(buscar.trim().toLocaleLowerCase())).length===0 && <p className="esc-muted">No hay evaluaciones con este filtro.</p>}
    {evaluaciones.filter(ev=>(estado==='todos'||Boolean(ev.publicada)===(estado==='publicada'))&&`${ev.titulo} ${ev.area} ${ev.institucion}`.toLocaleLowerCase().includes(buscar.trim().toLocaleLowerCase())).map(ev => <button type="button" key={ev.idEvaluacion} className="esc-listitem" onClick={() => verResultados(ev)}>
        <strong>{ev.titulo} · {ev.area}</strong><span>{ev.publicada?"Publicada":"Retirada"} · {ev.institucion} · {ev.nivel} {ev.grado}.º {ev.letra} ({ev.anio}) · {ev.entregas} entregas</span>
      </button>)}
    {seleccionada && <div className="esc-result"><div className="docente-lista-cabecera"><h3>Notas: {seleccionada.titulo}</h3><button className="docente-secundario" type="button" onClick={()=>{++turnoResultados.current;setSeleccionada(null);}}>Cerrar resultados</button></div><button className="docente-secundario" type="button" onClick={async()=>{try{await escolarApi(autorizacion,`/api/evaluaciones/docente/${seleccionada.idEvaluacion}/publicacion`,'PUT',{publicada:!seleccionada.publicada});setSeleccionada(null);await refrescar();}catch(e){setError(e.message)}}}>{seleccionada.publicada?'Retirar evaluación':'Volver a publicar'}</button>
      {resultados===null?<p role="status">Cargando resultados…</p>:resultados?.length === 0 ? <p className="esc-muted">Todavía no hay entregas.</p> :
        resultados?.map((r, i) => <div className="esc-summary" key={`${r.idEstudiante}-${i}`}>
          <strong>{r.nombre} {r.apellidos}</strong><span>{r.puntaje} / {r.maximo} puntos</span>
        </div>)}
    </div>}</>}
  </section>;
}
