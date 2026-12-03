// El servidor conserva la autoridad sobre el orden, el tiempo y la calificación.
export async function resolverControlConcurso(req,id,totalPreguntas,visible){
  const ruta=`/api/intentos/${id}`;
  let estado=await req(`${ruta}/control`);
  if(estado.finalizado)return {tipo:"resultado",estado};
  if(estado.preguntaActual!=null)return {tipo:visible()?"pregunta":"suspendido",estado};
  if(totalPreguntas>0&&estado.preguntas.length>=totalPreguntas)return {tipo:"finalizar",estado};
  if(!visible())return {tipo:"suspendido",estado};
  estado=await req(`${ruta}/control/iniciar`,{method:"POST"});
  if(estado.finalizado)return {tipo:"resultado",estado};
  if(estado.preguntaActual!=null)return {tipo:visible()?"pregunta":"suspendido",estado};
  if(totalPreguntas>0&&estado.preguntas.length>=totalPreguntas)return {tipo:"finalizar",estado};
  throw new Error("El servidor no devolvió la siguiente pregunta. Recupera el intento.");
}
export function avisoControlConcurso(estado){
  const ultima=estado.preguntas.filter(p=>p.estado!=="ACTIVA").at(-1);
  if(ultima?.motivoPenalizacion==="CAMBIO_PESTANA")return "La pregunta anterior recibió 0 puntos por el cambio de pestaña. Continúa con esta pregunta.";
  if(ultima?.motivoPenalizacion==="TIEMPO_AGOTADO")return "Se agotó el tiempo de la pregunta anterior. Continúa con esta pregunta.";
  return "";
}
