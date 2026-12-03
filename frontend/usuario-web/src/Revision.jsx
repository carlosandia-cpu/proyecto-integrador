import {useState} from 'react';
import './PulidoWeb.css';
import ImagenPractica from './ImagenPractica';
import {escolarApi} from './EscolarApi';
export default function Revision({tipo,id,auth}){
  const [filas,setFilas]=useState(null),[error,setError]=useState('');
  async function abrir(){try{setFilas(await escolarApi(auth,`/api/kairos/refuerzos/revision/${tipo}/${id}`));setError('')}catch(e){setError(e.message)}}
  return <div className="smartia-revision-contenido">{filas===null?<button type="button" className="smartia-revision-boton" onClick={abrir}>Revisar mis respuestas</button>:filas.map(f=><article key={f.id}><strong>{f.enunciado}</strong>{(tipo==='practica'||tipo==='concurso')&&<ImagenPractica tipo={tipo==='concurso'?'concurso':'pregunta'} id={f.id}/>}<p>{f.correcta?'Correcto.':f.elegida?'Respuesta incorrecta.':'Sin respuesta válida.'} {f.elegida && 'Elegiste: '+f.elegida+'.'} {tipo!=='concurso' && `Respuesta correcta: ${f.solucion ?? "—"}.`}</p>{tipo!=='concurso'&&f.explicacion&&<p>{f.explicacion}</p>}{tipo!=='concurso'&&!f.correcta&&f.temas&&<p>Repasa: {f.temas}.</p>}</article>)}{error&&<p role="alert">{error}</p>}</div>
}
