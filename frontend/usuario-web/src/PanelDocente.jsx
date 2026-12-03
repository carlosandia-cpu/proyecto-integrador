import { useCallback, useEffect, useRef, useState } from 'react';
import { escolarApi } from './EscolarApi';
import FormularioDocente from './FormularioDocente';
import './Escolar.css';
import Layout from './components/Layout';
import Icono from './Icono';
import './PanelDocente.css';

const destinos=[{id:'inicio',etiqueta:'Resumen',icono:'INICIO'},{id:'secciones',etiqueta:'Mis secciones',icono:'ESCUELA',grupo:'Aula'},{id:'solicitudes',etiqueta:'Solicitudes',icono:'EVALUACIONES',grupo:'Aula'},{id:'alumnos',etiqueta:'Mis estudiantes',icono:'PERFIL',grupo:'Aula'},{id:'evaluaciones',etiqueta:'Mis evaluaciones',icono:'EVALUACIONES',grupo:'Evaluaciones'},{id:'crear',etiqueta:'Crear evaluación',icono:'LECT',grupo:'Evaluaciones'}];
const iguales=(a,b)=>String(a)===String(b);
const nombre=a=>`${a.nombre} ${a.apellidos||''}`.trim();

export default function PanelDocente({usuario,autorizacion,cerrarSesion}) {
  const [vista,setVista]=useState('inicio');
  const [cargando,setCargando]=useState(true);
  const [detalleCargando,setDetalleCargando]=useState(false);
  const peticion=useRef(0);
  const [secciones,setSecciones]=useState([]);
  const [alumnos,setAlumnos]=useState([]);
  const [seccion,setSeccion]=useState(null);
  const [solicitudes,setSolicitudes]=useState([]);
  const [matriculados,setMatriculados]=useState([]);
  const [estudiante,setEstudiante]=useState(null);
  const [diagnostico,setDiagnostico]=useState(null);
  const [historial,setHistorial]=useState([]);
  const [paginaHistorial,setPaginaHistorial]=useState(0);
  const [total,setTotal]=useState(0);
  const [busqueda,setBusqueda]=useState('');
  const [filtros,setFiltros]=useState({filtro:'',tipo:'',desde:'',hasta:''});
  const cambiarFiltro=(key,value)=>{setFiltros(v=>({...v,[key]:value}));setPaginaHistorial(0);};
  const [error,setError]=useState('');
  const [aviso,setAviso]=useState('');
  const [ocupado,setOcupado]=useState(false);
  const cargar=useCallback(async()=>{
    setCargando(true);
    try{
      const [s,a]=await Promise.all([
        escolarApi(autorizacion,'/api/escuela/docente/secciones'),
        escolarApi(autorizacion,'/api/escuela/docente/estudiantes')]);
      setSecciones(s);setAlumnos(a);setError('');return s;
    }catch(e){setError(e.message);}finally{setCargando(false);}
  },[autorizacion]);
  useEffect(()=>{cargar();},[cargar]);
  async function abrirSeccion(s){
    const turno=++peticion.current;
    setSeccion(s);setEstudiante(null);setDiagnostico(null);setError('');setSolicitudes([]);setMatriculados([]);setDetalleCargando(true);
    try {
      const [sol,est]=await Promise.all([
        escolarApi(autorizacion,`/api/escuela/docente/secciones/${s.idSeccion}/solicitudes`),
        escolarApi(autorizacion,`/api/escuela/docente/secciones/${s.idSeccion}/estudiantes`)]);
      if(turno!==peticion.current)return;
      setSolicitudes(sol);setMatriculados(est);
      setSecciones(prev=>prev.map(x=>iguales(x.idSeccion,s.idSeccion)?{...x,pendientes:sol.filter(q=>q.estado==='PENDIENTE').length,matriculados:est.length}:x));
    }catch(e){if(turno===peticion.current)setError(e.message);}finally{if(turno===peticion.current)setDetalleCargando(false);}
  }
  function navegar(id){
    if(ocupado)return;
    setVista(id);setError('');setAviso('');setBusqueda('');setEstudiante(null);setDiagnostico(null);
    if(id==='solicitudes'||id==='secciones'||id==='inicio') cargar();
    if(id==='solicitudes'&&!seccion&&secciones.length===1) abrirSeccion(secciones[0]);
    if((id==='solicitudes'||id==='secciones')&&seccion) abrirSeccion(seccion);
    window.scrollTo(0,0);
  }
  async function actualizar(){setAviso('');await cargar();if(seccion&&(vista==='secciones'||vista==='solicitudes'))await abrirSeccion(seccion);}
  async function resolver(id,aprobar){
    setOcupado(true);setError('');setAviso('');
    try {
      await escolarApi(autorizacion,`/api/escuela/docente/solicitudes/${id}/resolver`,'POST',{aprobar});
      setAviso(aprobar?'Matrícula aprobada':'Solicitud rechazada');
      await cargar();await abrirSeccion(seccion);
    }catch(e){setError(e.message);}finally{setOcupado(false);}
  }
  function verEstudiante(a){setVista('alumnos');setEstudiante(a);setPaginaHistorial(0);setDiagnostico(null);setHistorial([]);setTotal(0);setFiltros({filtro:'',tipo:'',desde:'',hasta:''});window.scrollTo(0,0);}
  useEffect(()=>{
    if(!estudiante)return;
    let vigente=true;
    escolarApi(autorizacion,`/api/escuela/docente/estudiantes/${estudiante.idEstudiante}/diagnostico`)
      .then(x=>{if(vigente)setDiagnostico(x)}).catch(e=>{if(vigente)setError(e.message)});
    return ()=>{vigente=false};
  },[autorizacion,estudiante]);
  useEffect(()=>{
    if(!estudiante)return;
    let vigente=true; setHistorial([]);setTotal(0);
    const query=new URLSearchParams({pagina:paginaHistorial,...Object.fromEntries(Object.entries(filtros).filter(([,v])=>v))});
    escolarApi(autorizacion,`/api/escuela/docente/estudiantes/${estudiante.idEstudiante}/historial/pagina?${query}`)
      .then(r=>{if(vigente){setHistorial(r.filas);setTotal(r.total)}}).catch(e=>{if(vigente)setError(e.message)});
    return ()=>{vigente=false};
  },[autorizacion,estudiante,paginaHistorial,filtros]);
  const pendientes=solicitudes.filter(s=>s.estado==='PENDIENTE');
  const totalPendientes=secciones.reduce((n,s)=>n+Number(s.pendientes||0),0);
  const seccionActual=secciones.find(s=>iguales(s.idSeccion,seccion?.idSeccion));
  const alumnosFiltrados=alumnos.filter(a=>nombre(a).toLocaleLowerCase().includes(busqueda.trim().toLocaleLowerCase()));
  const elegirSeccion=s=>{setAviso('');abrirSeccion(s);};
  const selector=<label className="docente-campo">Sección<select value={seccionActual?.idSeccion??''} disabled={ocupado||cargando} onChange={e=>{const s=secciones.find(x=>iguales(x.idSeccion,e.target.value));if(s)elegirSeccion(s);else{++peticion.current;setSeccion(null);setDetalleCargando(false);setSolicitudes([]);setMatriculados([]);}}}><option value="">Selecciona una sección</option>{secciones.map(s=><option key={s.idSeccion} value={s.idSeccion}>{s.institucion} · {s.nivel} {s.grado}.º {s.letra} ({s.anio})</option>)}</select></label>;
  return <Layout usuario={usuario} destinos={destinos} actual={vista} navegar={navegar} cerrarSesion={cerrarSesion}>
    <main className="esc-wrap docente-panel" aria-busy={cargando}>
      <header className="docente-cabecera"><div><span className="esc-eyebrow">SEGUIMIENTO ACADÉMICO</span><h1>{vista==='inicio'?'Panel del docente':destinos.find(d=>d.id===vista)?.etiqueta}</h1><p className="esc-muted">{vista==='inicio'?`Bienvenido, ${usuario.nombre}. Gestiona tus clases y el aprendizaje de tus estudiantes.`:({secciones:'Consulta tus aulas y comparte sus códigos de invitación.',solicitudes:'Revisa las solicitudes de matrícula de tus secciones.',alumnos:'Consulta el rendimiento de tus estudiantes asignados.',evaluaciones:'Consulta las evaluaciones oficiales publicadas y sus entregas.',crear:'Prepara y publica una evaluación para tu sección.'})[vista]}</p></div>
      {!['crear','evaluaciones'].includes(vista)&&<button className="docente-secundario" disabled={cargando||detalleCargando||ocupado} onClick={actualizar}>{cargando?'Actualizando…':'Actualizar'}</button>}</header>
      {error&&<p className="esc-error" role="alert">{error}</p>}{aviso&&<p className="esc-ok" role="status">{aviso}</p>}
      {vista==='inicio'&&<><div className="docente-metricas">{[['Secciones asignadas',secciones.length,'secciones'],['Estudiantes asignados',alumnos.length,'alumnos'],['Solicitudes pendientes',totalPendientes,'solicitudes']].map(([t,n,id])=><article className="esc-stat" key={id}><small>{t}</small><strong>{cargando?'—':n}</strong><button className="docente-enlace" onClick={()=>navegar(id)}>Ver registros →</button></article>)}</div><h2 className="docente-subtitulo">Mi espacio docente</h2><div className="docente-modulos">{destinos.slice(1).map(d=><button key={d.id} className="docente-modulo" onClick={()=>navegar(d.id)}><span className="docente-icono"><Icono nombre={d.icono}/></span><strong>{d.etiqueta}</strong><small>{{secciones:'Consulta las aulas que tienes asignadas.',solicitudes:'Aprueba o rechaza solicitudes de ingreso.',alumnos:'Revisa resultados y desempeño por tema.',evaluaciones:'Consulta las entregas y gestiona publicaciones.',crear:'Diseña preguntas, imágenes y reglas de evaluación.'}[d.id]}</small><b>Abrir módulo →</b></button>)}</div></>}
      {vista==='secciones'&&<section className="esc-card"><h2>Secciones asignadas</h2>{!cargando&&!secciones.length&&<p className="esc-muted">No tienes secciones asignadas.</p>}{secciones.map(s=><article className="docente-fila" key={s.idSeccion}><div><strong>{s.institucion}</strong><p>{s.nivel} · {s.grado}.º {s.letra} · {s.anio}</p><p>{s.materias} · {s.pendientes??0} pendientes · {s.matriculados??0} matriculados</p><small>Código de invitación: <b>{s.codigoInvitacion}</b></small></div><div className="docente-acciones"><button className="docente-secundario" disabled={ocupado||cargando} onClick={()=>elegirSeccion(s)}>Ver alumnos</button><button className="docente-primario" disabled={ocupado||cargando} onClick={()=>{setVista('solicitudes');elegirSeccion(s);window.scrollTo(0,0);}}>Solicitudes</button></div></article>)}{seccionActual&&<div className="docente-detalle"><h3>Alumnos de {seccionActual.grado}.º {seccionActual.letra}</h3>{detalleCargando?<p role="status">Cargando…</p>:!matriculados.length?<p className="esc-muted">No hay matrículas aprobadas.</p>:matriculados.map(a=><button className="esc-listitem" key={a.idEstudiante} onClick={()=>verEstudiante(a)}>{nombre(a)}</button>)}</div>}</section>}
      {vista==='solicitudes'&&<section className="esc-card"><h2>Solicitudes de ingreso</h2>{selector}{!seccionActual?<p className="esc-muted">Selecciona una sección para revisar sus solicitudes.</p>:detalleCargando?<p role="status">Cargando solicitudes…</p>:<><h3>Pendientes ({pendientes.length})</h3>{pendientes.length===0?<p className="esc-muted">Sin solicitudes pendientes.</p>:pendientes.map(s=><div className="docente-fila" key={s.idSolicitud}><strong>{nombre(s)}</strong><div className="docente-acciones"><button className="docente-primario" disabled={ocupado||cargando} onClick={()=>resolver(s.idSolicitud,true)}>Aprobar</button><button className="docente-secundario" disabled={ocupado||cargando} onClick={()=>resolver(s.idSolicitud,false)}>Rechazar</button></div></div>)}<h3>Solicitudes resueltas</h3>{solicitudes.filter(s=>s.estado!=='PENDIENTE').length===0?<p className="esc-muted">Sin solicitudes resueltas.</p>:solicitudes.filter(s=>s.estado!=='PENDIENTE').map(s=><div key={s.idSolicitud} className="docente-fila"><strong>{nombre(s)}</strong><span className="esc-pill">{s.estado==='APROBADA'?'Aprobada':s.estado==='RECHAZADA'?'Rechazada':s.estado}</span></div>)}</>}</section>}
      {vista==='alumnos'&&<section className="esc-card">{estudiante?<button className="docente-secundario" onClick={()=>{setEstudiante(null);setError('');}}>← Volver a estudiantes</button>:<><h2>Estudiantes asignados</h2><label className="docente-campo">Buscar estudiante<input type="search" value={busqueda} onChange={e=>setBusqueda(e.target.value)} placeholder="Nombre o apellidos"/></label>{!cargando&&!alumnosFiltrados.length&&<p className="esc-muted">No hay estudiantes con esa búsqueda.</p>}{alumnosFiltrados.map(a=><article className="docente-fila" key={a.idEstudiante}><div><strong>{nombre(a)}</strong><p>Estudiante #{a.idEstudiante}</p></div><button className="docente-primario" onClick={()=>verEstudiante(a)}>Ver ficha →</button></article>)}</>}
          {estudiante&&<div className="esc-result">
            <h2>{estudiante.nombre} {estudiante.apellidos}</h2>
            <p className="esc-muted">Indicadores de aprendizaje e historial. Las evaluaciones oficiales se identifican por su tipo.</p>
            {!diagnostico?<p className="esc-muted">Cargando diagnóstico...</p>:<>
             <h3>Resultados por materia</h3>
             <div className="esc-tiles">{diagnostico.areas.map(a=><div className="esc-tile" key={a.area}><strong>{a.area}</strong><b>{a.porcentajeAciertos.toFixed(2)} %</b><small>{a.correctas}/{a.totalPreguntas} correctas · {a.diagnostico.replaceAll('_',' ')}</small></div>)}</div>
             <h3>Desempeño por tema</h3>
             {diagnostico.temas.length===0?<p className="esc-muted">No existen datos suficientes por tema.</p>:<div className="esc-tiles">{diagnostico.temas.map(t=><div className="esc-tile" key={t.idTema}><strong>{t.tema}</strong><b>{t.porcentajeAciertos.toFixed(2)} %</b><small>{t.preguntasDistintas} pregunta(s) diferentes · {t.diagnostico.replaceAll('_',' ')}</small></div>)}</div>}
            </>}
            <h3>Historial de resultados</h3>
            <div className="esc-fields"><label>Nombre de actividad o evaluación<input value={filtros.filtro} onChange={e=>cambiarFiltro('filtro',e.target.value)} /></label>
            <label>Tipo<select value={filtros.tipo} onChange={e=>cambiarFiltro('tipo',e.target.value)}><option value="">Todos</option><option>PRACTICA</option><option>CONCURSO</option><option>EVALUACION</option></select></label>
            <div className="esc-cols">{['desde','hasta'].map(k=><label key={k}>{k==='desde'?'Desde':'Hasta'}<input type="date" value={filtros[k]} onChange={e=>cambiarFiltro(k,e.target.value)} /></label>)}</div></div>
            <p>{total} registros</p>
            {historial.length===0?<p className="esc-muted">Sin intentos finalizados.</p>:<>
              <div className="esc-table-wrap"><table className="esc-table"><thead><tr><th>Tipo</th><th>Evaluación</th><th>Puntaje</th><th>Fecha</th></tr></thead><tbody>
                {historial.map(h=><tr key={h.tipo+'-'+h.idIntento}><td>{h.tipo}</td><td>{h.actividad}</td><td>{h.puntaje}</td><td>{h.fechaFinalizacion?.replace('T',' ').slice(0,16) || '—'}</td></tr>)}
              </tbody></table></div>
              <nav className="esc-paginacion" aria-label="Páginas del historial">
                <button type="button" disabled={paginaHistorial===0} onClick={()=>setPaginaHistorial(p=>p-1)}>← Anterior</button>
                <span>Página {paginaHistorial+1} de {Math.ceil(total/5)}</span>
                <button type="button" disabled={(paginaHistorial+1)*5>=total} onClick={()=>setPaginaHistorial(p=>p+1)}>Siguiente →</button>
              </nav>
            </>}
          </div>}
      </section>}
      <div style={{display:['crear','evaluaciones'].includes(vista)?undefined:'none'}}><FormularioDocente autorizacion={autorizacion} secciones={secciones} modo={vista==='crear'?'crear':'lista'} abrirCreador={()=>navegar('crear')}/></div>
    </main>
  </Layout>;
}
