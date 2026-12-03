import { useCallback, useEffect, useRef, useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkMath from 'remark-math';
import rehypeKatex from 'rehype-katex';
import 'katex/dist/katex.min.css';
import './Kairos.css';
import { escolarApi } from './EscolarApi';
import Icono from './Icono';
import Refuerzo from './Refuerzo';
import './Refuerzo.css';
import './Escolar.css';

const EJEMPLOS = [
  'Explícame cómo sumar fracciones paso a paso.',
  '¿Cómo puedo comprender mejor un texto?',
  'Según mis resultados, ¿qué debería practicar?',
];

function prepararMatematicas(contenido) {
  if (typeof contenido !== 'string') return '';
  return contenido
    .replace(/\\\[([\s\S]*?)\\\]/g,(_,x)=>`\n\n$$\n${x.trim()}\n$$\n\n`)
    .replace(/\\\(([\s\S]*?)\\\)/g,(_,x)=>`$${x.trim()}$`)
    .replace(/(?<!\\)\$\$([\s\S]*?)(?<!\\)\$\$/g,(_,x)=>`\n\n$$\n${x.trim()}\n$$\n\n`)
    .replace(/\n{4,}/g,'\n\n\n');
}

export default function Kairos({ autorizacion, nombre }) {
  const [modo,setModo]=useState('chat');
  const [practicaVisitada,setPracticaVisitada]=useState(false);
  const [diagnostico,setDiagnostico]=useState([]);
  useEffect(()=>{let activo=true;escolarApi(autorizacion,'/sesion').then(u=>u?.idEstudiante?escolarApi(autorizacion,`/api/estudiantes/${u.idEstudiante}/diagnostico`):null).then(d=>{if(activo&&d)setDiagnostico(d.temas||[])}).catch(()=>{});return()=>{activo=false}},[autorizacion]);
  const [conversaciones,setConversaciones]=useState([]);
  const [idConversacion,setIdConversacion]=useState(null);
  const [mensajes,setMensajes]=useState([]);
  const [pregunta,setPregunta]=useState('');
  const [error,setError]=useState('');
  const [cargando,setCargando]=useState(true);
  const [enviando,setEnviando]=useState(false);
  const [foto,setFoto]=useState(null);
  const [consentimiento,setConsentimiento]=useState(false);
  const [vistaPrevia,setVistaPrevia]=useState('');
  const [chatEliminar,setChatEliminar]=useState(null);
  const [eliminando,setEliminando]=useState(false);
  const [esperaLarga,setEsperaLarga]=useState(false);
  const dialogRef=useRef(null);
  const archivoRef=useRef(null);
  const preguntaRef=useRef(null);
  const adjuntos=useRef(new Map());
  // Miniaturas locales: no se guardan en el servidor ni en el almacenamiento del navegador.
  const miniaturas=useRef(new Map());
  const intentosImagen=useRef(new Map());
  function mensajesGuardados(lista){
    return lista.map(m=>({id:m.idMensaje,rol:m.rol,texto:m.texto,estado:'ok',imagen:miniaturas.current.get(String(m.idMensaje))?.url}));
  }
  const finRef=useRef(null);
  const enviandoRef=useRef(false);
  const idChatRef=useRef(null);

  async function cargarConversaciones() {
    const lista=await escolarApi(autorizacion,'/api/kairos/conversaciones');
    setConversaciones(lista);
    return lista;
  }
  const abrir=useCallback(async(id)=>{
    if(enviandoRef.current)return;
    setFoto(null);setConsentimiento(false);setPregunta('');adjuntos.current.clear();intentosImagen.current.clear();
    setError('');setCargando(true);
    try {
      const lista=await escolarApi(autorizacion,`/api/kairos/conversaciones/${id}/mensajes`);
      idChatRef.current=id;setIdConversacion(id);
      setMensajes(mensajesGuardados(lista));
    }catch(ex){setError(ex.message);}finally{setCargando(false);}
  },[autorizacion]);

  useEffect(()=>{
    let activo=true;
    async function iniciar(){
      try {
        const lista=await escolarApi(autorizacion,'/api/kairos/conversaciones');
        if(!activo)return;
        setConversaciones(lista);
        if(lista.length)await abrir(lista[0].idConversacion);
      }catch(ex){if(activo)setError(ex.message);}finally{if(activo)setCargando(false);}
    }
    iniciar();return()=>{activo=false;};
  },[autorizacion,abrir]);
  useEffect(()=>{const panel=finRef.current?.parentElement;if(panel)panel.scrollTop=panel.scrollHeight;},[mensajes,enviando]);
  useEffect(()=>{
    if(!foto){setVistaPrevia('');return;}
    const url=URL.createObjectURL(foto);setVistaPrevia(url);
    return ()=>URL.revokeObjectURL(url);
  },[foto]);
  useEffect(()=>{
    if(!enviando){setEsperaLarga(false);return;}
    const t=setTimeout(()=>setEsperaLarga(true),15000);
    return ()=>clearTimeout(t);
  },[enviando]);
  useEffect(()=>{
    const dialog=dialogRef.current;
    if(chatEliminar && dialog && !dialog.open)dialog.showModal();
    else if(!chatEliminar && dialog?.open)dialog.close();
  },[chatEliminar]);
  function quitarFoto(){setFoto(null);setConsentimiento(false);if(archivoRef.current)archivoRef.current.value='';}
  function elegirFoto(archivo){
    if(!archivo || enviandoRef.current)return;
    if(!['image/png','image/jpeg'].includes(archivo.type) || archivo.size>2000000){
      setError('Selecciona una imagen PNG o JPEG de hasta 2 MB.');return;
    }
    setError('');setFoto(archivo);setConsentimiento(false);
  }
  function pegarFoto(e){
    if(enviandoRef.current || cargando)return;
    const item=Array.from(e.clipboardData?.items||[]).find(x=>x.kind==='file'&&x.type.startsWith('image/'));
    if(item){e.preventDefault();elegirFoto(item.getAsFile());}
  }

  function nuevoChat(){
    if(enviandoRef.current)return;
    idChatRef.current=null;setIdConversacion(null);setMensajes([]);setPregunta('');setError('');quitarFoto();adjuntos.current.clear();intentosImagen.current.clear();
  }
  async function eliminarChat(id){
    if(enviandoRef.current || eliminando)return;
    setEliminando(true);setError('');
    try{
      await escolarApi(autorizacion,`/api/kairos/conversaciones/${id}`,'DELETE');
      for(const [clave,miniatura] of miniaturas.current){if(String(miniatura.chat)===String(id))miniaturas.current.delete(clave);}
      const restantes=await cargarConversaciones();
      if(idChatRef.current===id){
        idChatRef.current=null;setIdConversacion(null);setMensajes([]);quitarFoto();adjuntos.current.clear();
        if(restantes.length)await abrir(restantes[0].idConversacion);
      }
    }catch(ex){setError(ex.message);}
    finally{setEliminando(false);setChatEliminar(null);}
  }

  async function preguntar(texto, idReintento=null){
    if(enviandoRef.current || cargando || eliminando || !texto.trim())return;
    if(!idReintento && foto && !consentimiento){setError('Autoriza el envío de la imagen a Gemini.');return;}
    enviandoRef.current=true;setEnviando(true);setError('');
    const localId=idReintento ?? crypto.randomUUID();
    if(idReintento) setMensajes(prev=>prev.map(m=>m.id===idReintento?{...m,estado:'pendiente'}:m));
    else setMensajes(prev=>[...prev,{id:localId,rol:'usuario',texto,estado:'pendiente',requiereImagen:!!foto}]);
    try {
      if(!idReintento && foto){
        if(!consentimiento) throw new Error('Autoriza el envío de la imagen a Gemini.');
        if(foto.size>2000000 || !['image/png','image/jpeg'].includes(foto.type))throw new Error('Selecciona JPEG o PNG de hasta 2 MB.');
        const archivo=foto;
        const dataUrl=await new Promise((resolve,reject)=>{const r=new FileReader();r.onload=()=>resolve(String(r.result));r.onerror=()=>reject(new Error('No se pudo leer la imagen.'));r.readAsDataURL(archivo)});
        const b64=dataUrl.split(',')[1];
        adjuntos.current.set(localId,b64);
        let miniatura=dataUrl;
        try {
          const bitmap=await createImageBitmap(archivo);
          try {
            const escala=Math.min(1,480/Math.max(bitmap.width,bitmap.height));
            const canvas=document.createElement('canvas');canvas.width=Math.max(1,Math.round(bitmap.width*escala));canvas.height=Math.max(1,Math.round(bitmap.height*escala));
            canvas.getContext('2d').drawImage(bitmap,0,0,canvas.width,canvas.height);
            miniatura=canvas.toDataURL('image/jpeg',0.84);
          } finally {bitmap.close();}
        }catch { /* usar la imagen original si no se puede crear la miniatura */ }
        intentosImagen.current.set(localId,{url:miniatura,previos:new Set(mensajes.filter(m=>m.estado==='ok').map(m=>String(m.id)))});
        setMensajes(prev=>prev.map(m=>m.id===localId?{...m,imagen:miniatura}:m));
        quitarFoto();
      }
      let chat=idChatRef.current;
      if(chat===null){
        const nuevo=await escolarApi(autorizacion,'/api/kairos/conversaciones','POST');
        chat=nuevo.idConversacion;idChatRef.current=chat;setIdConversacion(chat);
      }
      const resultado=await escolarApi(autorizacion,`/api/kairos/conversaciones/${chat}/preguntar`,'POST',{pregunta:texto,solicitudId:localId,imagen:adjuntos.current.get(localId),autorizoImagen:adjuntos.current.has(localId)},AbortSignal.timeout(185000));
      const guardados=await escolarApi(autorizacion,`/api/kairos/conversaciones/${chat}/mensajes`);
      const imagen=intentosImagen.current.get(localId);
      if(imagen){
        // Vincular solo cuando el intercambio guardado se identifica sin ambigüedad.
        const candidatos=guardados.filter((m,i)=>m.rol==='usuario' && m.texto===texto.trim() && !imagen.previos.has(String(m.idMensaje)) && guardados[i+1]?.rol==='kairos' && guardados[i+1]?.texto===resultado?.respuesta);
        if(candidatos.length===1){
          miniaturas.current.set(String(candidatos[0].idMensaje),{url:imagen.url,chat});
          if(miniaturas.current.size>40)miniaturas.current.delete(miniaturas.current.keys().next().value);
        }
      }
      setMensajes(mensajesGuardados(guardados));
      adjuntos.current.delete(localId);intentosImagen.current.delete(localId);
      await cargarConversaciones();
    }catch(ex){
      setError(ex.name==='TimeoutError'||ex.name==='AbortError'?'KAIROS no respondió a tiempo. Puedes reintentar el mensaje.':ex.message);
      setMensajes(prev=>prev.map(m=>m.id===localId?{...m,estado:'error'}:m));
    }finally{enviandoRef.current=false;setEnviando(false);}
  }
  function enviar(e){
    e?.preventDefault();const texto=pregunta.trim();if(!texto || enviandoRef.current || cargando || eliminando || (foto&&!consentimiento))return;
    setPregunta('');preguntar(texto);
  }

  return <div className="kairos-pagina">
    <div className="kairos-modos" style={{marginLeft:18}}><button type="button" aria-pressed={modo==='chat'} onClick={()=>setModo('chat')}>Conversar con KAIROS</button><button type="button" aria-pressed={modo==='practica'} disabled={enviando||eliminando} onClick={()=>{setPracticaVisitada(true);setModo('practica')}}>Práctica interactiva</button></div>
    <div className="kairos-refuerzo" hidden={modo!=='practica'}>{practicaVisitada&&<><Refuerzo auth={autorizacion} diagnostico={diagnostico} onExplicar={texto=>{setPregunta(texto);setModo('chat')}}/></>}</div>
    <main hidden={modo!=='chat'} className="kairos-contenedor kairos-historial-layout">
      <aside className="kairos-lista" aria-label="Historial de conversaciones">
        <div className="kairos-lista-cabeza"><strong>Mis conversaciones</strong><button onClick={nuevoChat} disabled={enviando||eliminando}>+ Nueva</button></div>
        <p>Privadas · Puedes eliminarlas cuando quieras.</p>
        {conversaciones.length===0?<p className="kairos-lista-vacia">Sin conversaciones guardadas.</p>:
          conversaciones.map(c=><div key={c.idConversacion} className={'kairos-historial-item'+(idConversacion===c.idConversacion?' kairos-historial-activo':'')}>
            <button disabled={enviando||eliminando} className="kairos-abrir-chat" onClick={()=>abrir(c.idConversacion)} title={c.titulo}>{c.titulo}</button>
            <button disabled={enviando||eliminando} className="kairos-borrar-chat" title="Eliminar conversación" aria-label={`Eliminar ${c.titulo}`} onClick={()=>setChatEliminar(c)}>✕</button>
          </div>)}
      </aside>
      <div className="kairos-zona-chat">
        <div className="kairos-encabezado"><span className="kairos-etiqueta">TUTOR EDUCATIVO INTELIGENTE</span><h1><span className="kairos-marca-icono"><Icono nombre="KAIROS"/></span> KAIROS</h1><p>Hola, {nombre || 'estudiante'}. ¿Qué aprendemos hoy?</p></div>
        <section className="kairos-panel" aria-label="Conversación con Kairos">
          <div className="kairos-conversacion" aria-live="polite">
            {cargando && <p className="kairos-lista-vacia">Cargando conversación...</p>}
            {!cargando && mensajes.length===0 && <div className="kairos-bienvenida"><div className="kairos-bot-icono"><Icono nombre="KAIROS"/></div><h2>¿Con qué tema empezamos?</h2><p>Puedes preguntarme por tus temas o por tus resultados académicos.</p><div className="kairos-ejemplos">{EJEMPLOS.map(x=><button key={x} onClick={()=>setPregunta(x)}>{x}</button>)}</div></div>}
            {mensajes.map(m=><div key={m.id} className={`kairos-mensaje ${m.rol==='usuario'?'kairos-mio':'kairos-ia'}`}>
              <span className="kairos-autor">{m.rol==='usuario'?'Tú':<><Icono nombre="KAIROS"/> KAIROS</>}</span>
              <div className="kairos-texto">{m.rol==='usuario'&&m.imagen&&<img className="kairos-imagen-enviada" src={m.imagen} alt="Imagen enviada con el mensaje"/>}{m.rol==='kairos'?<ReactMarkdown remarkPlugins={[[remarkMath,{singleDollarTextMath:true}]]} rehypePlugins={[rehypeKatex]}>{prepararMatematicas(m.texto)}</ReactMarkdown>:m.texto}</div>
              {m.estado==='error'&&<button className="kairos-reintentar" onClick={()=>preguntar(m.texto,m.id)} disabled={enviando||eliminando||(m.requiereImagen&&!adjuntos.current.has(m.id))}>↻ Reintentar este mensaje</button>}
            </div>)}
            {enviando&&<div className="kairos-mensaje kairos-ia"><span className="kairos-autor"><Icono nombre="KAIROS"/> KAIROS</span><div className="kairos-texto" role="status"><span className="kairos-espera"/> {esperaLarga?'La consulta está tardando más de lo habitual.':'Preparando una explicación…'}</div></div>}
            <div ref={finRef}/>
          </div>
          {error&&<div className="kairos-error" role="alert">{error}</div>}
          <form className="kairos-form" onSubmit={enviar} onPaste={pegarFoto}>
            {foto&&<div className="kairos-adjunto">
              {vistaPrevia&&<img src={vistaPrevia} alt="Vista previa de la imagen adjunta"/>}
              <div className="kairos-adjunto-info"><strong>{foto.name}</strong><small>{Math.ceil(foto.size/1024)} KB · Imagen adjunta</small></div>
              <button type="button" className="kairos-quitar" disabled={enviando||eliminando} onClick={quitarFoto} aria-label="Quitar imagen">×</button>
            </div>}
            <label htmlFor="kairos-pregunta" className="kairos-sr">Escribe tu pregunta</label>
            <textarea ref={preguntaRef} id="kairos-pregunta" value={pregunta} onChange={e=>setPregunta(e.target.value)} maxLength={2000} rows={2} placeholder="Escribe tu pregunta o pega una imagen…" disabled={enviando||cargando||eliminando} onKeyDown={e=>{if(e.key==='Enter'&&!e.shiftKey&&!e.nativeEvent.isComposing){e.preventDefault();enviar();}}}/>
            <div className="kairos-herramientas">
              <input ref={archivoRef} className="kairos-sr" type="file" tabIndex={-1} accept="image/jpeg,image/png" onChange={e=>{elegirFoto(e.target.files?.[0]);e.target.value='';}}/>
              <button type="button" className="kairos-adjuntar" disabled={enviando||cargando||eliminando} onClick={()=>archivoRef.current?.click()}><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round"><path d="M20 11l-9 9a6 6 0 0 1-8-8l10-10a4 4 0 0 1 6 6L9 18a2 2 0 0 1-3-3l9-9"/></svg> Adjuntar imagen</button>
              <small>PNG/JPEG · hasta 2 MB</small>
              <button className="kairos-enviar" type="submit" disabled={enviando||cargando||eliminando||!pregunta.trim()||(foto&&!consentimiento)}>{enviando?'Consultando…':'Enviar'} <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M12 19V5m-7 7 7-7 7 7"/></svg></button>
            </div>
            {foto&&<label className="kairos-consentimiento"><input type="checkbox" checked={consentimiento} disabled={enviando||eliminando} onChange={e=>setConsentimiento(e.target.checked)}/> Acepto enviar esta imagen a Gemini para su análisis.</label>}
            <small>Enter para enviar · Shift + Enter para otra línea · Ctrl + V para pegar una imagen.</small>
          </form>
        </section>
      </div>
    </main>
    <dialog ref={dialogRef} className="kairos-dialog" aria-labelledby="kairos-dialog-titulo" onCancel={e=>{e.preventDefault();if(!eliminando)setChatEliminar(null);}}>
      <div className="kairos-dialog-icono"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round"><path d="M3 6h18M8 6V3h8v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/></svg></div>
      <h2 id="kairos-dialog-titulo">¿Eliminar conversación?</h2>
      <p>Se eliminarán todos los mensajes de «{chatEliminar?.titulo}». Esta acción no se puede deshacer.</p>
      <div className="kairos-dialog-acciones"><button type="button" autoFocus disabled={eliminando} onClick={()=>setChatEliminar(null)}>Cancelar</button><button type="button" className="kairos-dialog-eliminar" disabled={eliminando||!chatEliminar} onClick={()=>eliminarChat(chatEliminar.idConversacion)}>{eliminando?'Eliminando…':'Eliminar conversación'}</button></div>
    </dialog>
  </div>;
}
