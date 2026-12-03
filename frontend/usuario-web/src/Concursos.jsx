import ImagenPractica from './ImagenPractica';
import Icono from "./Icono";
import Revision from './Revision';
import { apiFetch } from './sesion';
import { useCallback, useEffect, useRef, useState } from "react";
import "./Concursos.css";
import { resolverControlConcurso, avisoControlConcurso } from "./controlConcurso.js";
const API="";
const niveles=["Sin nivel","Básico","Intermedio","Avanzado"];
const tiempo=(n)=>`${String(Math.floor(Math.max(0,n)/60)).padStart(2,"0")}:${String(Math.max(0,n)%60).padStart(2,"0")}`;

export default function Concursos({volver,autorizacion,idEstudiante}) {
  const [catalogo,setCatalogo]=useState([]);
  const [estados,setEstados]=useState({});
  const [concurso,setConcurso]=useState(null);
  const [intento,setIntento]=useState(null);
  const [preguntas,setPreguntas]=useState([]);
  const [control,setControl]=useState(null);
  const [fase,setFase]=useState("catalogo"); // catalogo, cargando, pregunta, suspendido, recuperacion, resultado, ranking
  const [seleccion,setSeleccion]=useState(null);
  const [resultado,setResultado]=useState(null);
  const [ranking,setRanking]=useState([]);
  const [cargandoRanking,setCargandoRanking]=useState(false);
  const [nivelFiltro,setNivelFiltro]=useState("");
  const [error,setError]=useState("");
  const [aviso,setAviso]=useState("");
  const [ocupado,setOcupado]=useState(false);
  const [confirmacion,setConfirmacion]=useState(null);
  const dialogoRef=useRef(null);
  useEffect(()=>{
    const dialogo=dialogoRef.current;
    if(confirmacion && dialogo && !dialogo.open) dialogo.showModal();
    if(!confirmacion && dialogo?.open) dialogo.close();
  },[confirmacion]);
  const [segundos,setSegundos]=useState({total:0,pregunta:0});
  const [plazos,setPlazos]=useState({total:null,pregunta:null});
  const faseRef=useRef(fase),preguntaRef=useRef(null),pendienteRef=useRef(null),accionRef=useRef(false);
  function cambiarFase(nueva) { faseRef.current=nueva; setFase(nueva); }

  const req=useCallback(async(ruta,opciones={})=>{
    const r=await apiFetch(`${API}${ruta}`,{...opciones,headers:{Accept:"application/json",
      ...(opciones.body?{"Content-Type":"application/json"}:{}),
      ...(autorizacion?{Authorization:autorizacion}:{}),...opciones.headers}});
    if(!r.ok) {
      let mensaje=`Error HTTP ${r.status}`;
      try{const d=await r.json(); mensaje=d.message||d.mensaje||d.detail||mensaje;}catch{}
      const e=new Error(mensaje); e.status=r.status; throw e;
    }
    return r.status===204?null:r.json();
  },[autorizacion]);

  const cargar=useCallback(async()=>{
    try{
      const original=await req("/api/concursos");
      let metadatos=[];try{metadatos=await req("/api/concursos-web/niveles");}catch{}
      const lista=original.map(c=>({...c,...metadatos.find(m=>Number(m.idConcurso)===Number(c.idConcurso))})).sort((a,b)=>b.idConcurso-a.idConcurso);
      const pares=await Promise.all(lista.map(async x=>{
        try{return [x.idConcurso,await req(`/api/intentos/estado/${x.idConcurso}`)];}
        catch(e){return [x.idConcurso,{error:e.message}];}
      }));
      setCatalogo(lista);setEstados(Object.fromEntries(pares));
    }catch(e){setError(`No se pudieron cargar los concursos: ${e.message}`);}
  },[req]);
  useEffect(()=>{cargar();},[cargar]);

  function fijarPlazos(estado) {
    const now=Date.now();
    const actual=estado.preguntas?.find(p=>p.idPregunta===estado.preguntaActual);
    setPlazos({
      total:now+(estado.segundosConcursoRestantes||0)*1000,
      pregunta:actual?now+(actual.segundosRestantes||0)*1000:null
    });
    setSegundos({total:estado.segundosConcursoRestantes||0,pregunta:actual?.segundosRestantes||0});
  }
  useEffect(()=>{
    if(!intento||fase==="resultado"||fase==="catalogo"||fase==="ranking")return;
    const tick=()=>setSegundos({
      total:plazos.total?Math.max(0,Math.ceil((plazos.total-Date.now())/1000)):0,
      pregunta:plazos.pregunta?Math.max(0,Math.ceil((plazos.pregunta-Date.now())/1000)):0
    });
    tick();const id=setInterval(tick,250);return()=>clearInterval(id);
  },[intento,fase,plazos]);

  async function obtenerResultado(id) {
    const r=await req(`/api/intentos/${id}/resultado`);
    setResultado(r);cambiarFase("resultado");setControl(null);setPlazos({total:null,pregunta:null});return r;
  }
  async function sincronizar(id,lista) {
    const actual=await resolverControlConcurso(req,id,lista.length,()=>document.visibilityState!=="hidden");
    if(actual.tipo==="resultado") { await obtenerResultado(id); return; }
    if(actual.tipo==="finalizar") {
      try { const r=await req(`/api/intentos/${id}/finalizar`,{method:"POST"});setResultado(r);cambiarFase("resultado");setControl(null);setPlazos({total:null,pregunta:null}); }
      catch(e){if(e.status===409) await obtenerResultado(id);else throw e;}
      return;
    }
    setControl(actual.estado);fijarPlazos(actual.estado);
    preguntaRef.current=actual.estado.preguntaActual;
    setSeleccion(null);setAviso(avisoControlConcurso(actual.estado));
    cambiarFase(actual.tipo==="pregunta"?"pregunta":"suspendido");
  }
  function falloRecuperable(e) {setError(e.message);cambiarFase("recuperacion");}
  async function abrir(item,recuperar) {
    if(accionRef.current)return;accionRef.current=true;setOcupado(true);setError("");cambiarFase("cargando");
    try{
      const est=await req(`/api/intentos/estado/${item.idConcurso}`);
      let id=est.idIntentoActivo,numero=est.numeroIntento;
      if(!id){
        if(recuperar||!est.puedeParticipar)throw new Error("No tienes participaciones disponibles");
        const nuevo=await req("/api/intentos",{method:"POST",body:JSON.stringify({idConcurso:item.idConcurso,idEstudiante})});
        id=nuevo.idIntento;numero=nuevo.numeroIntento;
      }
      const lista=await req(`/api/intentos/${id}/preguntas`);
      setConcurso(item);setPreguntas(lista);setIntento({idIntento:id,numeroIntento:numero});setResultado(null);
      await sincronizar(id,lista);
    }catch(e){cambiarFase("catalogo");setIntento(null);await cargar();setError(`No se pudo abrir el concurso: ${e.message}. Puedes reabrirlo para recuperar el intento.`);}
    finally{accionRef.current=false;setOcupado(false);}
  }
  async function continuar() {
    if(accionRef.current||!intento)return;
    accionRef.current=true;setOcupado(true);setError("");cambiarFase("cargando");
    try{await sincronizar(intento.idIntento,preguntas);}
    catch(e){falloRecuperable(e);}
    finally{accionRef.current=false;setOcupado(false);}
  }
  async function confirmar() {
    if(accionRef.current||seleccion==null||!control?.preguntaActual)return;
    accionRef.current=true;setOcupado(true);setError("");cambiarFase("cargando");
    const id=control.preguntaActual;
    try{
      await req(`/api/intentos/${intento.idIntento}/control/${id}/responder`,{
        method:"POST",body:JSON.stringify({idPregunta:id,idOpcion:seleccion})});
    }catch(e){setError(`Se verificará la respuesta: ${e.message}`);}
    try{await sincronizar(intento.idIntento,preguntas);}catch(e){falloRecuperable(e);}
    finally{accionRef.current=false;setOcupado(false);}
  }
  // Los relojes y puntos son autoritativos en Spring/MariaDB.
  useEffect(()=>{
    if(fase!=="pregunta"||!intento||accionRef.current)return;
    if(segundos.total!==0&&segundos.pregunta!==0)return;
    accionRef.current=true;cambiarFase("cargando");
    sincronizar(intento.idIntento,preguntas).catch(falloRecuperable)
      .finally(()=>{accionRef.current=false;});
  },[fase,intento,segundos.total,segundos.pregunta,preguntas]);
  // Una salida penaliza la pregunta activa. No se inicia otra mientras la pestaña esté oculta.
  useEffect(()=>{
    if(!intento)return;
    const alCambiar=async()=>{
      if(document.visibilityState==="hidden"){
        if(faseRef.current!=="pregunta"||preguntaRef.current==null||accionRef.current||pendienteRef.current)return;
        const id=preguntaRef.current;cambiarFase("suspendido");setSeleccion(null);
        pendienteRef.current=req(`/api/intentos/${intento.idIntento}/control/${id}/penalizar`,{
          method:"POST",keepalive:true}).then(()=>({ok:true}),e=>({ok:false,error:e}));
        return;
      }
      if(!pendienteRef.current&&faseRef.current!=="suspendido")return;
      if(accionRef.current)return;
      accionRef.current=true;
      cambiarFase("cargando");setError("");
      try{
        if(pendienteRef.current){
          const p=pendienteRef.current;const respuesta=await p;pendienteRef.current=null;
          if(!respuesta.ok){
            // El servidor puede haber guardado la penalización aunque se perdiera la respuesta.
            const estado=await req(`/api/intentos/${intento.idIntento}/control`);
            if(!estado.finalizado&&estado.preguntaActual===preguntaRef.current){
              await req(`/api/intentos/${intento.idIntento}/control/${preguntaRef.current}/penalizar`,{method:"POST"});
            }
          }
        }
        await sincronizar(intento.idIntento,preguntas);
      }catch(e){falloRecuperable(e);}
      finally{accionRef.current=false;}
    };
    document.addEventListener("visibilitychange",alCambiar);
    return()=>document.removeEventListener("visibilitychange",alCambiar);
  },[intento,req,preguntas]);

  async function mostrarRanking(item) {
    setError("");setRanking([]);setConcurso(item);cambiarFase("ranking");setCargandoRanking(true);
    try{setRanking(await req(`/api/concursos-web/ranking/${item.idConcurso}`));}
    catch(e){setError(e.message);}finally{setCargandoRanking(false);}
  }
  async function volverCatalogo(){
    setConcurso(null);setIntento(null);setPreguntas([]);setControl(null);setResultado(null);
    cambiarFase("catalogo");setError("");setPlazos({total:null,pregunta:null});await cargar();
  }
  const pregunta=preguntas.find(p=>p.idPregunta===control?.preguntaActual);
  const indice=preguntas.findIndex(p=>p.idPregunta===control?.preguntaActual);
  const boton={background:"var(--sm-action,#43358c)",color:"white",border:0,borderRadius:10,padding:"12px 18px",cursor:"pointer"};
  return <div className="concursos-pagina">
    <main className="concursos-contenido">
      <div className="concursos-titulo"><span>DESAFÍOS EDUCATIVOS</span><h1>Concursos</h1>
      <p>Compite en desafíos académicos y demuestra tus conocimientos.</p>
      {["pregunta", "recuperacion", "suspendido", "cargando"].includes(fase) && <button type="button" className="smartia-volver-local" disabled={ocupado||fase==="cargando"||fase==="suspendido"} onClick={volverCatalogo}>← Volver a concursos</button>}</div>
      {error&&<div className="concursos-error" role="alert">{error}</div>}
      {fase==="catalogo"&&<><h2>Concursos disponibles</h2><label className="concurso-filtro">Dificultad <select value={nivelFiltro} onChange={e=>setNivelFiltro(e.target.value)}><option value="">Todas</option>{niveles.slice(1).map((n,i)=><option key={n} value={i+1}>{n}</option>)}</select></label><div className="concursos-grid">
        {catalogo.filter(item=>!nivelFiltro||String(item.nivel)===nivelFiltro).map(item=>{const e=estados[item.idConcurso];return <article className="concurso-card" key={item.idConcurso}>
          <span className="concurso-etiqueta">CONCURSO</span><h3>{item.titulo}</h3><p>{item.descripcion}</p>
          <div className="concurso-datos"><span>{item.area||"General"} · {niveles[item.nivel]||"Sin nivel"}</span><span>Duración total: {item.duracionMinutos} min</span>
            <span>Tres oportunidades por concurso</span></div>
          <p>Disponibles: {e?.intentosDisponibles??"—"} de {e?.maxIntentos??3} · Se renuevan 24 h después del tercer inicio</p>{e?.error&&<p style={{color:"var(--sm-fg-b91c1c,#a33130)"}}>Estado no disponible: {e.error}</p>}
          <div style={{display:"flex",gap:12,flexWrap:"wrap"}}>
            <button style={boton} disabled={!e||(!e.puedeParticipar&&!e.idIntentoActivo)||ocupado}
              onClick={()=>e.idIntentoActivo?abrir(item,true):setConfirmacion(item)}>
              {e?.idIntentoActivo?"Continuar concurso":e?.puedeParticipar?"Participar":e?.intentosDisponibles===0?"Intentos agotados":"No disponible"}</button>
            <button style={boton} onClick={()=>mostrarRanking(item)}>Ver clasificación</button>
          </div></article>})}</div></>}
      {fase==="cargando"&&<section className="concurso-cuestionario"><h2>Comprobando estado...</h2></section>}
      {(fase==="pregunta"||fase==="recuperacion"||fase==="suspendido")&&<section className="concurso-cuestionario">
        <div className="concurso-detalle"><div><span className="concurso-etiqueta">CONCURSO EN CURSO</span>
          <h2>{concurso?.titulo}</h2><p>{concurso?.descripcion}</p></div><div className="concurso-datos">
          <span>Tiempo total: <strong>{tiempo(segundos.total)}</strong></span>
          <span>Intento histórico N.º {intento?.numeroIntento}</span></div></div>
        {fase==="recuperacion"?<div className="concurso-recuperacion" role="status">
          <p>No se pudo sincronizar el intento. El reloj del concurso sigue avanzando.</p>
          <button style={boton} onClick={continuar} disabled={ocupado}>Recuperar intento</button>
        </div>:fase==="suspendido"?<p role="status">Recuperando el concurso al regresar a la pestaña…</p>:
        pregunta?<>{aviso&&<div className="concurso-aviso-transicion" role="status">{aviso}</div>}<div className="concurso-progreso">Pregunta {indice+1} de {preguntas.length}</div>
          <h3>Tiempo de esta pregunta: {tiempo(segundos.pregunta)}</h3>
          <p>Si se agota el tiempo o cambias de pestaña, solo esta pregunta recibe 0 puntos.</p>
          <>{concurso?.contenidoLectura&&<div className="concurso-pregunta"><strong>Texto de lectura</strong><p style={{whiteSpace:"pre-wrap"}}>{concurso.contenidoLectura}</p></div>}</><div className="concurso-pregunta"><p>{pregunta.puntos} puntos</p><h2>{pregunta.enunciado}</h2></div>
          <ImagenPractica tipo="concurso" id={pregunta.idPregunta}/><div className="concurso-opciones">{pregunta.opciones.map(op=><button
            key={op.idOpcion} type="button" className="concurso-opcion" aria-pressed={seleccion===op.idOpcion} disabled={ocupado||segundos.total===0||segundos.pregunta===0}
            onClick={()=>setSeleccion(op.idOpcion)}>
            {op.texto}</button>)}</div>
          <div className="concurso-acciones smartia-acciones-pregunta" style={{justifyContent:"flex-end"}}><button style={boton}
            disabled={seleccion==null||ocupado||segundos.total===0||segundos.pregunta===0}
            onClick={confirmar}>{indice===preguntas.length-1?"Confirmar y finalizar":"Confirmar y continuar"}</button></div></>:
          <p>Recuperando la pregunta...</p>}
      </section>}
      {fase==="resultado"&&<section className="concurso-cuestionario"><h2 className="smartia-resultado-titulo"><Icono nombre="CONCURSOS"/> Concurso finalizado</h2>
        <p>{concurso?.titulo}</p><div className="concurso-resumen"><div><span>Puntaje obtenido</span><strong>{resultado?.puntaje??0} pts</strong></div><div><span>Respuestas correctas</span><strong>{resultado?.respuestasCorrectas??0} / {resultado?.totalPreguntas??0}</strong></div></div><div className="smartia-revision"><Revision tipo="concurso" id={intento?.idIntento} auth={autorizacion}/></div>
        <div style={{display:"flex",gap:12,flexWrap:"wrap"}}>
          <button style={boton} onClick={()=>mostrarRanking(concurso)}>Ver clasificación</button>
          <button style={boton} onClick={volverCatalogo}>Volver a concursos</button></div></section>}
      {fase==="ranking"&&<section className="concurso-cuestionario"><h2 className="smartia-resultado-titulo"><Icono nombre="CONCURSOS"/> Ranking de {concurso?.titulo}</h2>
        <p>Se ordena por mejor puntaje y, en caso de empate, menor tiempo. Se muestra el colegio de la matrícula activa actual. Los nombres se sustituyen por alias.</p>{cargandoRanking&&<p>Cargando clasificación…</p>}{!cargandoRanking&&!error&&!ranking.length&&<p>Aún no hay participaciones finalizadas.</p>}<div className="concurso-ranking-tabla" style={{overflowX:"auto"}}><table style={{width:"100%",borderCollapse:"collapse"}}><thead><tr>
          {["Posición","Participante","Colegio","Puntos","Tiempo","Intentos"].map(t=><th key={t} style={{padding:14,textAlign:"left"}}>{t}</th>)}
          </tr></thead><tbody>{ranking.map(r=><tr key={r.posicion} className={r.esMio?"concurso-mi-posicion":""}>
            <td style={{padding:14}}><span className={"concurso-posicion"+(r.posicion<=3?" top":"")}>{r.posicion}</span></td><td style={{padding:14}}>{r.estudiante}{r.esMio?" (Tú)":""}</td><td style={{padding:14}}>{r.colegio}</td>
            <td style={{padding:14}}>{r.mejorPuntaje}</td><td style={{padding:14}}>{r.tiempoSegundos} s</td>
            <td style={{padding:14}}>{r.intentosRealizados}</td></tr>)}</tbody></table></div>
        <div className="concurso-acciones"><button style={boton} onClick={resultado?()=>cambiarFase("resultado"):volverCatalogo}>Volver</button></div></section>}
    </main>
    <dialog ref={dialogoRef} className="concurso-confirmacion" onCancel={()=>setConfirmacion(null)} aria-labelledby="confirmar-concurso-titulo">
      {confirmacion && <><Icono nombre="CONCURSOS"/><h2 id="confirmar-concurso-titulo">¿Iniciar concurso?</h2><p><strong>{confirmacion.titulo}</strong></p>
        <p>Duración total: {confirmacion.duracionMinutos} minutos. Al iniciar se consumirá una oportunidad de este concurso. El cronómetro comenzará y seguirá avanzando aunque salgas.</p>
        <div className="concurso-confirmacion-acciones"><button type="button" className="concurso-cancelar" autoFocus onClick={()=>setConfirmacion(null)}>Cancelar</button><button type="button" style={boton} onClick={()=>{const item=confirmacion;setConfirmacion(null);abrir(item,false);}}>Iniciar concurso</button></div></>}
    </dialog></div>;
}
