import {useState} from 'react';
import {escolarApi} from './EscolarApi';
const campos={
  instituciones:[['codigo','Código'],['nombre','Nombre']],
  usuarios:[['nombre','Nombre'],['apellidos','Apellidos'],['correo','Correo']],
  secciones:[['nivel','Nivel'],['grado','Grado'],['letra','Sección'],['anio','Año']]
};
export default function EditarGestion({auth,entidad,id,fila,recargar}){
  const [datos,setDatos]=useState(null),[error,setError]=useState(''),[enCurso,setEnCurso]=useState(false);
  async function guardar(e){
    e.preventDefault();setError('');setEnCurso(true);
    try{await escolarApi(auth,'/api/admin/'+entidad+'/'+id,'PUT',datos);await recargar();setDatos(null)}
    catch(ex){setError(ex.message)}finally{setEnCurso(false)}
  }
  if(!datos)return <button type="button" onClick={()=>setDatos({...fila,activo:Boolean(Number(fila.activo))})}>Editar · {Number(fila.activo)?'Activo':'Inactivo'}</button>;
  return <form onSubmit={guardar} className="esc-fields">{campos[entidad].map(([k,n])=><label key={k}>{n}{k==='nivel'?<select value={datos[k]} onChange={e=>setDatos({...datos,[k]:e.target.value})}><option>PRIMARIA</option><option>SECUNDARIA</option></select>:<input required value={datos[k]} onChange={e=>setDatos({...datos,[k]:e.target.value})} />}</label>)}
    <label><input type="checkbox" checked={datos.activo} onChange={e=>setDatos({...datos,activo:e.target.checked})}/> Activo</label>{error&&<p role="alert">{error}</p>}
    <button disabled={enCurso}>Guardar cambios</button><button type="button" onClick={()=>setDatos(null)}>Cancelar</button>
  </form>;
}
