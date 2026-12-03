import {useEffect,useState} from 'react';
import {apiFetch} from './sesion';
import './ImagenPractica.css';

export const MAX_IMAGEN=2*1024*1024;
export const MAX_TOTAL_IMAGENES=3*1024*1024;
export function imagenBase64(file){
  if(!file)return Promise.resolve(null);
  return new Promise((resolve,reject)=>{
    const reader=new FileReader();
    reader.onload=()=>resolve(reader.result);
    reader.onerror=()=>reject(new Error('No se pudo leer la imagen.'));
    reader.readAsDataURL(file);
  });
}
export function SelectorImagen({archivo,onChange,etiqueta='Imagen de la pregunta (opcional)',disabled=false,contexto='práctica'}){
  const [url,setUrl]=useState(''),[error,setError]=useState('');
  useEffect(()=>{
    if(!archivo){setUrl('');return;}
    const u=URL.createObjectURL(archivo);setUrl(u);
    return ()=>URL.revokeObjectURL(u);
  },[archivo]);
  function elegir(e){
    const f=e.target.files?.[0];e.target.value='';if(!f)return;
    if(!['image/png','image/jpeg'].includes(f.type)||!f.size||f.size>MAX_IMAGEN){setError('Selecciona PNG o JPEG de hasta 2 MB.');return;}
    setError('');onChange(f);
  }
  return <div className="practica-adjunto"><label>{etiqueta}<input type="file" accept="image/png,image/jpeg" onChange={elegir} disabled={disabled}/></label><small>PNG o JPEG · 2 MB por imagen · 3 MB en total por {contexto}.</small>{error&&<p role="alert">{error}</p>}{archivo&&<div className="practica-adjunto-preview">{url&&<img className="practica-imagen" src={url} alt="Vista previa de la imagen adjunta" onError={()=>setError('No se pudo previsualizar esta imagen.')}/>}<div><span>{archivo.name}</span><button type="button" className="admin-secundario" disabled={disabled} onClick={()=>{onChange(null);setError('')}}>Quitar imagen</button></div></div>}</div>;
}
export default function ImagenPractica({tipo='pregunta',id,alt='Imagen de apoyo para la pregunta'}){
  const [estado,setEstado]=useState({clave:'',url:'',error:false});
  const clave=tipo+'/'+id;
  useEffect(()=>{
    if(!id)return;
    const controller=new AbortController();let objeto='';
    apiFetch('/api/practicas-imagenes/'+clave,{signal:controller.signal}).then(async r=>{
      if(r.status===204||r.status===404){if(!controller.signal.aborted)setEstado({clave,url:'',error:false});return;}
      if(!r.ok)throw new Error('Imagen no disponible');
      const blob=await r.blob();if(controller.signal.aborted)return;
      objeto=URL.createObjectURL(blob);setEstado({clave,url:objeto,error:false});
    }).catch(()=>{if(!controller.signal.aborted)setEstado({clave,url:'',error:true})});
    return ()=>{controller.abort();if(objeto)URL.revokeObjectURL(objeto)};
  },[clave,id]);
  if(!id||estado.clave!==clave)return null;
  if(estado.error)return <small role="status">No se pudo cargar la imagen.</small>;
  return estado.url?<img className="practica-imagen" src={estado.url} alt={alt}/>:null;
}
