import assert from 'node:assert/strict';
import {resolverControlConcurso as resolver,avisoControlConcurso as aviso} from '../frontend/usuario-web/src/controlConcurso.js';
const respondida={idPregunta:1,estado:'RESPONDIDA'};
const penalizada={idPregunta:1,estado:'PENALIZADA',motivoPenalizacion:'CAMBIO_PESTANA'};
const vencida={idPregunta:1,estado:'VENCIDA',motivoPenalizacion:'TIEMPO_AGOTADO'};
const activa={idPregunta:2,estado:'ACTIVA',segundosRestantes:60};
const estado=(preguntas=[],preguntaActual=null,finalizado=false)=>({preguntas,preguntaActual,finalizado,segundosConcursoRestantes:100});
async function escenario(estados,esperado,vis=true,veces=estados.length){
  const llamadas=[];let i=0;
  const r=await resolver(async(ruta,op)=>{llamadas.push([ruta,op?.method||'GET']);assert.ok(i<estados.length);return estados[i++];},7,2,()=>vis);
  assert.equal(r.tipo,esperado);assert.equal(llamadas.length,veces);assert.equal(llamadas[0][0],'/api/intentos/7/control');
  if(veces===2)assert.deepEqual(llamadas[1],['/api/intentos/7/control/iniciar','POST']);return r;
}
await escenario([estado(),estado([{...activa,idPregunta:1}],1)],'pregunta');
await escenario([estado([respondida]),estado([respondida,activa],2)],'pregunta');
await escenario([estado([respondida,activa],2)],'pregunta');
await escenario([estado([penalizada])],'suspendido',false);
assert.match(aviso((await escenario([estado([penalizada]),estado([penalizada,activa],2)],'pregunta')).estado),/0 puntos/);
assert.match(aviso((await escenario([estado([vencida]),estado([vencida,activa],2)],'pregunta')).estado),/agotó/);
assert.equal(aviso(estado([respondida,activa],2)),'');
await escenario([estado([respondida,{...respondida,idPregunta:2}])],'finalizar');
await escenario([estado([],null,true)],'resultado');
await escenario([estado(),estado([],null,true)],'resultado');
await escenario([estado([respondida,activa],2)],'suspendido',false);
await assert.rejects(()=>resolver(async()=>estado(),7,2,()=>true),/no devolvió/);
console.log('OK: 11 escenarios de sincronización, avisos y recuperación inválida.');
