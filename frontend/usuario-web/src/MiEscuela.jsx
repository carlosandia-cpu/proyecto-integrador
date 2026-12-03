import { useCallback, useEffect, useState } from 'react';
import { escolarApi } from './EscolarApi';
import Icono from './Icono';
import './Escolar.css';
import './EspacioEstudiante.css';

export default function MiEscuela({ autorizacion }) {
  const [codigo,setCodigo] = useState('');
  const [solicitudes,setSolicitudes] = useState([]);
  const [secciones,setSecciones] = useState([]);
  const [aviso,setAviso] = useState('');
  const [error,setError] = useState('');
  const [cargando,setCargando] = useState(true);
  const [enviando,setEnviando] = useState(false);
  const [tab,setTab] = useState('secciones');
  const cargar = useCallback(async () => {
    setCargando(true); setError('');
    try {
      const [a,b] = await Promise.all([
        escolarApi(autorizacion,'/api/escuela/mis-solicitudes'),
        escolarApi(autorizacion,'/api/escuela/mis-secciones')
      ]);
      setSolicitudes(a);setSecciones(b);
    } catch (e) {setError(e.message);}
    finally {setCargando(false);}
  },[autorizacion]);
  useEffect(()=>{cargar();},[cargar]);
  async function enviar(e) {
    e.preventDefault(); if(enviando || !codigo.trim()) return;
    setEnviando(true);setError('');setAviso('');
    try {
      const r=await escolarApi(autorizacion,'/api/escuela/solicitudes','POST',{codigoInvitacion:codigo.trim().toUpperCase()});
      setAviso(r.mensaje || 'Solicitud registrada');setCodigo('');setTab('solicitudes');await cargar();
    }catch(ex){setError(ex.message);}finally{setEnviando(false);}
  }
  const pendientes=solicitudes.filter(s=>s.estado==='PENDIENTE').length;
  return <div className="esc-page espacio-escuela"><main className="esc-wrap">
    <span className="esc-eyebrow">ORGANIZACIÓN ESCOLAR</span><h1>Mi escuela</h1>
    <p className="esc-muted">Consulta tus secciones o solicita matrícula con el código que te entregue tu docente.</p>
    <div className="espacio-metricas"><article><small>Secciones matriculadas</small><b>{cargando?'—':secciones.length}</b></article><article><small>Solicitudes pendientes</small><b>{cargando?'—':pendientes}</b></article><article><small>Solicitudes registradas</small><b>{cargando?'—':solicitudes.length}</b></article></div>
    <div className="espacio-tabs" aria-label="Secciones de Mi escuela">{[['secciones','Mis secciones'],['solicitudes','Mis solicitudes'],['matricula','Solicitar matrícula']].map(([id,t])=><button key={id} type="button" aria-pressed={tab===id} onClick={()=>{setTab(id);setAviso('');}}>{t}</button>)}<button type="button" onClick={()=>{setAviso('');cargar();}} disabled={cargando||enviando}>Actualizar</button></div>
    {aviso&&<p className="esc-ok" role="status">{aviso}</p>}{error&&<p className="esc-error" role="alert">{error}</p>}
    {cargando&&<p role="status" className="esc-muted">Cargando datos escolares...</p>}
    {tab==='matricula'&&<section className="esc-card"><h2>Solicitar matrícula</h2><p className="esc-muted">El código identifica tu colegio, grado y sección. Tu docente revisará la solicitud antes de aprobar tu ingreso. Al aprobarse, tendrás acceso a las evaluaciones de las materias que correspondan.</p><form className="esc-formrow" onSubmit={enviar}><label>Código de invitación<input placeholder="Ejemplo: ABCD1234XY" maxLength={16} value={codigo} onChange={e=>setCodigo(e.target.value.toUpperCase())} required autoComplete="off"/></label><button disabled={enviando||!codigo.trim()}>{enviando?'Enviando...':'Solicitar ingreso'}</button></form></section>}
    {!cargando&&tab==='secciones'&&<section className="esc-card"><h2>Mis secciones</h2>{secciones.length===0?<div className="espacio-vacio"><Icono nombre="ESCUELA"/><p>Aún no tienes una matrícula aprobada.</p><button className="esc-accion" onClick={()=>setTab('matricula')}>Solicitar matrícula</button></div>:<div className="espacio-secciones">{secciones.map(s=><article key={s.idSeccion}><div className="espacio-icono"><Icono nombre="ESCUELA"/></div><div><h3>{s.institucion}</h3><p>{s.nivel} · {s.grado}.º {s.letra} · {s.anio}</p><span className="espacio-estado aprobada">Matriculado</span></div></article>)}</div>}</section>}
    {!cargando&&tab==='solicitudes'&&<section className="esc-card"><h2>Estado de mis solicitudes</h2>{solicitudes.length===0?<div className="espacio-vacio"><Icono nombre="EVALUACIONES"/><p>No has enviado solicitudes.</p></div>:<div className="esc-table-wrap"><table className="esc-table"><thead><tr><th>Colegio</th><th>Sección</th><th>Año</th><th>Estado</th></tr></thead><tbody>{solicitudes.map(s=><tr key={s.idSolicitud}><td>{s.institucion}</td><td>{s.nivel} {s.grado}.º {s.letra}</td><td>{s.anio}</td><td><span className={'espacio-estado '+String(s.estado).toLowerCase()}>{({PENDIENTE:'Pendiente',APROBADA:'Aprobada',RECHAZADA:'Rechazada'})[s.estado]||s.estado}</span></td></tr>)}</tbody></table></div>}</section>}
  </main></div>;
}
