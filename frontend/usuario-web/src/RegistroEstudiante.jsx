import {useState} from 'react';
import {apiFetch} from './sesion';
import './RegistroEstudiante.css';
const inicial={nombre:'',apellidos:'',correo:'',clave:'',confirmar:''};
export default function RegistroEstudiante({volver,creado}){
 const [datos,setDatos]=useState(inicial),[error,setError]=useState(''),[ocupado,setOcupado]=useState(false),[visible,setVisible]=useState(false);
 const campo=k=>({value:datos[k],onChange:e=>setDatos(p=>({...p,[k]:e.target.value})),disabled:ocupado,required:true});
 async function enviar(e){
  e.preventDefault();if(ocupado)return;setError('');
  if(datos.clave!==datos.confirmar){setError('Las contraseñas no coinciden.');return;}
  if(datos.clave.length<10||new TextEncoder().encode(datos.clave).length>72){setError('La contraseña debe tener al menos 10 caracteres y hasta 72 bytes.');return;}
  setOcupado(true);
  try{
   await apiFetch('/sesion');
   const {nombre,apellidos,correo,clave}=datos;
   const r=await apiFetch('/sesion/registro',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({nombre:nombre.trim(),apellidos:apellidos.trim(),correo:correo.trim(),clave})});
   const res=await r.json().catch(()=>({}));
   if(!r.ok)throw new Error(res.mensaje||`No se pudo crear la cuenta (HTTP ${r.status}).`);
   creado(correo.trim().toLowerCase());
  }catch(ex){setError(ex.message);}finally{setOcupado(false);}
 }
 return <form className="login-card registro-card" onSubmit={enviar}>
  <span className="login-etiqueta">TU ESPACIO DE APRENDIZAJE</span><h2>Crea tu cuenta</h2><p>Practica a tu ritmo. Podrás unirte a tu sección más adelante con el código de tu docente.</p>
  <div className="registro-nombres"><label>Nombres<input {...campo('nombre')} maxLength={100} autoComplete="given-name"/></label><label>Apellidos<input {...campo('apellidos')} maxLength={120} autoComplete="family-name"/></label></div>
  <label>Correo electrónico<input {...campo('correo')} type="email" maxLength={180} autoComplete="email" placeholder="correo@ejemplo.com"/></label>
  <label>Contraseña<input {...campo('clave')} type={visible?'text':'password'} minLength={10} maxLength={72} autoComplete="new-password"/></label>
  <small className="registro-ayuda">Mínimo 10 caracteres, máximo 72 bytes.</small>
  <label>Confirmar contraseña<input {...campo('confirmar')} type={visible?'text':'password'} minLength={10} maxLength={72} autoComplete="new-password"/></label>
  <button type="button" className="ver-clave" aria-pressed={visible} disabled={ocupado} onClick={()=>setVisible(v=>!v)}>{visible?'Ocultar contraseñas':'Mostrar contraseñas'}</button>
  {error&&<div className="mensaje-error" role="alert">{error}</div>}
  <button className="boton-principal" disabled={ocupado}>{ocupado?'Creando cuenta…':'Crear cuenta de estudiante'}</button>
  <p className="nota-login">¿Ya tienes cuenta? <button type="button" className="registro-enlace" disabled={ocupado} onClick={volver}>Iniciar sesión</button></p>
 </form>;
}
