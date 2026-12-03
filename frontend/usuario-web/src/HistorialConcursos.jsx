import {useEffect,useMemo,useState} from 'react';
import {escolarApi} from './EscolarApi';
import Revision from './Revision';

export default function HistorialConcursos({auth,alumno}) {
  const [filas,setFilas]=useState(null),[error,setError]=useState(''),[version,setVersion]=useState(0);
  useEffect(()=>{let activo=true;setFilas(null);setError('');
    escolarApi(auth,'/api/kairos/refuerzos/concursos').then(r=>{if(activo)setFilas(r)}).catch(e=>{if(activo)setError(e.message)});
    return()=>{activo=false};
  },[auth,alumno,version]);
  const grupos=useMemo(()=>{const m=new Map();for(const f of filas||[]){if(!m.has(f.idConcurso))m.set(f.idConcurso,[]);m.get(f.idConcurso).push(f)}return [...m.values()]},[filas]);
  return <section className="perfil-academico-seccion">
    <div className="perfil-academico-seccion-titulo"><h2>Mi historial de concursos</h2><button type="button" onClick={()=>setVersion(v=>v+1)}>Actualizar</button></div>
    <p className="perfil-academico-ayuda">Tus intentos finalizados. No forman parte de tus notas oficiales.</p>
    {error?<p role="alert" className="esc-error">{error}</p>:filas===null?<p role="status">Cargando concursos...</p>:!filas.length?<p>Aún no tienes concursos finalizados.</p>:<>
      <div className="perfil-academico-metricas"><article><span>Concursos realizados</span><strong>{grupos.length}</strong></article><article><span>Participaciones</span><strong>{filas.length}</strong></article><article><span>Mejor puntaje registrado</span><strong>{Math.max(...filas.map(f=>Number(f.puntaje)))} pts</strong></article></div>
      {grupos.map(g=>{const mejor=[...g].sort((a,b)=>Number(b.puntaje)-Number(a.puntaje)||a.tiempoSegundos-b.tiempoSegundos||a.idIntento-b.idIntento)[0];return <article className="perfil-academico-tarjeta perfil-concurso" key={g[0].idConcurso}>
        <div className="perfil-academico-fila"><div><h3>{g[0].titulo}</h3><small>{g[0].area}</small></div><strong>{mejor.puntaje} pts</strong></div>
        <p>{g.length} intento(s) finalizado(s) · Mejor tiempo asociado: {mejor.tiempoSegundos} s</p>
        <details><summary>Ver historial de intentos</summary>{g.map(f=><div className="perfil-concurso-intento" key={f.idIntento}><strong>Intento {f.numeroIntento} · {f.puntaje} pts</strong><p>{String(f.fecha).replace('T',' ').slice(0,16)} · {f.tiempoSegundos} s</p><Revision tipo="concurso" id={f.idIntento} auth={auth}/></div>)}</details>
      </article>})}
    </>}
  </section>;
}
