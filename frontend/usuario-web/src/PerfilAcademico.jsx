import Icono from './Icono';
import HistorialConcursos from './HistorialConcursos';
import { escolarApi } from './EscolarApi';
import Refuerzo from './Refuerzo';
import { apiFetch } from './sesion';
import { useEffect, useMemo, useState } from "react";
import "./PerfilAcademico.css";
import "./Escolar.css";
import "./EspacioEstudiante.css";

const API = "";

const textosDiagnostico = {
  SIN_RESPUESTAS: "Sin respuestas registradas",
  DATOS_INSUFICIENTES: "Datos insuficientes",
  FORTALEZA_PRELIMINAR: "Fortaleza preliminar",
  EN_PROCESO: "En proceso",
  REQUIERE_REFUERZO: "Requiere refuerzo",
};

function porcentajeValido(valor) {
  const n = Number(valor);
  return Number.isFinite(n) ? Math.min(100, Math.max(0, n)) : 0;
}

function porcentajeTexto(valor) {
  return `${porcentajeValido(valor).toLocaleString("es-PE", {
    maximumFractionDigits: 2,
  })} %`;
}

function sugerencia(tema) {
  const respondidas = (tema.correctas || 0) + (tema.incorrectas || 0);
  if (!respondidas) return "Resuelve una práctica de este tema para obtener información inicial.";
  if (tema.diagnostico === "DATOS_INSUFICIENTES") {
    return "Practica con preguntas nuevas. Todavía no hay variedad suficiente para evaluar el dominio del tema.";
  }
  if (tema.diagnostico === "REQUIERE_REFUERZO") {
    return "Conviene repasar los conceptos básicos y resolver ejercicios paso a paso.";
  }
  if (tema.diagnostico === "EN_PROCESO") {
    return "Continúa practicando y revisa las respuestas que te resultaron difíciles.";
  }
  return "Prueba ejercicios un poco más exigentes para consolidar lo aprendido.";
}

export default function PerfilAcademico({ usuario, autorizacion, volver, abrirKairos }) {
  const [diagnostico, setDiagnostico] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState("");
  const [recargar, setRecargar] = useState(0);
  const [tab, setTab] = useState('resumen');
  const [materia, setMateria] = useState('');
  const [oficiales, setOficiales] = useState(null);
  const [errorOficial, setErrorOficial] = useState('');
  useEffect(() => {
    if (!autorizacion) return;
    let activo = true;
    setOficiales(null); setErrorOficial('');
    escolarApi(autorizacion, '/api/evaluaciones/estudiante').then(datos => {
      if (activo) setOficiales(datos.filter(e => e.entregada === true || Number(e.entregada) === 1));
    }).catch(e => { if (activo) setErrorOficial(e.message); });
    return () => { activo = false; };
  }, [autorizacion, recargar]);

  useEffect(() => {
    if (!usuario?.idEstudiante || !autorizacion) {
      setError("No se identificó al estudiante.");
      setCargando(false);
      return;
    }

    const controlador = new AbortController();
    async function cargar() {
      setCargando(true);
      setError("");
      try {
        const respuesta = await apiFetch(
          `${API}/api/estudiantes/${usuario.idEstudiante}/diagnostico`,
          {
            signal: controlador.signal,
            headers: { Authorization: autorizacion, Accept: "application/json" },
          }
        );
        if (respuesta.status === 401 || respuesta.status === 403) {
          throw new Error("La sesión no tiene acceso al diagnóstico. Vuelve a iniciar sesión.");
        }
        if (!respuesta.ok) throw new Error(`No se pudo cargar el perfil académico (HTTP ${respuesta.status}).`);
        const datos = await respuesta.json();
        if (!Array.isArray(datos.areas) || !Array.isArray(datos.temas)) {
          throw new Error("El backend todavía no devuelve el diagnóstico por temas. Revisa que esté actualizado.");
        }
        if (!controlador.signal.aborted) setDiagnostico(datos);
      } catch (e) {
        if (e.name !== "AbortError" && !controlador.signal.aborted) {
          setError(e instanceof TypeError ? "No se pudo conectar con Spring Boot (puerto 8081)." : e.message);
        }
      } finally {
        if (!controlador.signal.aborted) setCargando(false);
      }
    }
    cargar();
    return () => controlador.abort();
  }, [usuario?.idEstudiante, autorizacion, recargar]);

  const areas = diagnostico?.areas || [];
  const temas = diagnostico?.temas || [];
  const resumen = useMemo(() => {
    const total = areas.reduce((n, a) => n + Number(a.totalPreguntas || 0), 0);
    const correctas = areas.reduce((n, a) => n + Number(a.correctas || 0), 0);
    const sinResponder = areas.reduce((n, a) => n + Number(a.sinResponder || 0), 0);
    return { total, correctas, sinResponder, porcentaje: total ? (correctas * 100) / total : 0 };
  }, [areas]);
  const materias = [...new Set(temas.map(t => t.area))];
  const temasVisibles = temas.filter(t => !materia || t.area === materia);
  const temasPrioritarios = [...temas]
    .filter(t => Number(t.incorrectas || 0) > 0 || Number(t.sinResponder || 0) > 0)
    .sort((a, b) => porcentajeValido(a.porcentajeAciertos) - porcentajeValido(b.porcentajeAciertos));

  return (
    <div className="perfil-academico-pagina">
      <main className="perfil-academico-contenido">
        <p className="perfil-academico-sobre">SEGUIMIENTO DEL APRENDIZAJE</p>
        <h1>Mi perfil académico</h1>
        <p className="perfil-academico-descripcion">Tus resultados reales y recomendaciones iniciales para seguir aprendiendo.</p>
        <section className="perfil-academico-identidad">
          <span className="perfil-academico-avatar">{(usuario?.nombre || "E").slice(0, 1).toUpperCase()}</span>
          <div>
            <h2>{usuario?.nombre} {usuario?.apellidos || ""}</h2>
            <p>{usuario?.correo}</p>
            <small>Estudiante · Perfil privado</small>
          </div>
        </section>

        <div className="espacio-tabs" aria-label="Secciones del perfil">{[['resumen','Resumen'],['temas','Por tema'],['oficiales','Notas oficiales'],['concursos','Concursos'],['refuerzo','Refuerzo']].map(([id,texto]) => <button type="button" key={id} aria-pressed={tab===id} onClick={()=>setTab(id)}>{texto}</button>)}</div>
        {tab === 'oficiales' && <section className="perfil-academico-seccion"><div className="perfil-academico-seccion-titulo"><h2>Calificaciones oficiales</h2><button type="button" onClick={()=>setRecargar(v=>v+1)}>Actualizar</button></div><p className="perfil-academico-ayuda">Solo evaluaciones entregadas a tus docentes. No incluye prácticas ni concursos.</p>{errorOficial ? <p role="alert" className="esc-error">{errorOficial}</p> : oficiales === null ? <p role="status">Cargando calificaciones...</p> : oficiales.length === 0 ? <p>Aún no tienes calificaciones oficiales.</p> : <div className="espacio-notas">{oficiales.map(e=><article key={e.idEvaluacion}><Icono nombre="EVALUACIONES"/><div><strong>{e.titulo}</strong><small>{e.area} · {e.nivel} {e.grado}.º {e.letra}</small></div><b>{e.puntaje ?? '—'} / {e.maximo ?? '—'}</b></article>)}</div>}</section>}
        {tab === 'concursos' && <HistorialConcursos auth={autorizacion} alumno={usuario?.idEstudiante}/> }
        {tab !== 'oficiales' && tab !== 'concursos' && cargando && <section className="perfil-academico-nota">Cargando diagnóstico...</section>}
        {tab !== 'oficiales' && tab !== 'concursos' && error && <section className="perfil-academico-error" role="alert">{error} <button type="button" onClick={() => setRecargar(v => v + 1)}>Reintentar</button></section>}

        {!cargando && !error && diagnostico && (
          <>
            {tab === "resumen" && <><p className="perfil-academico-ayuda">Indicadores de prácticas y concursos finalizados. No son notas oficiales.</p><div className="perfil-academico-metricas">
              <article><span>Preguntas evaluadas</span><strong>{resumen.total}</strong><small>Incluye varios intentos</small></article>
              <article><span>Respuestas correctas</span><strong>{resumen.correctas}</strong><small>De prácticas y concursos finalizados</small></article>
              <article><span>Aciertos registrados</span><strong>{porcentajeTexto(resumen.porcentaje)}</strong><small>Sobre el total, incluidas las no respondidas</small></article>
            </div>

            <section className="perfil-academico-seccion">
              <div className="perfil-academico-seccion-titulo"><h2>Rendimiento por materia</h2><button type="button" onClick={() => setRecargar(v => v + 1)}>Actualizar</button></div>
              {!areas.length ? <p>Aún no tienes evaluaciones finalizadas.</p> : (
                <div className="perfil-academico-tarjetas">
                  {areas.map(a => (
                    <article className="perfil-academico-tarjeta" key={a.area}>
                      <div className="perfil-academico-fila"><h3>{a.area}</h3><strong>{porcentajeTexto(a.porcentajeAciertos)}</strong></div>
                      <div className="perfil-academico-progreso" aria-label={`Porcentaje de aciertos en ${a.area}`}><span style={{ width: `${porcentajeValido(a.porcentajeAciertos)}%` }} /></div>
                      <p>{a.correctas} correctas · {a.incorrectas} incorrectas · {a.sinResponder} sin responder</p>
                      <span className="perfil-academico-etiqueta">{textosDiagnostico[a.diagnostico] || a.diagnostico}</span>
                    </article>
                  ))}
                </div>
              )}
            </section>

            </>}
            {tab === 'temas' && <section className="perfil-academico-seccion">
              <div className="perfil-academico-seccion-titulo"><h2>Análisis por tema</h2><label className="espacio-filtro">Materia <select value={materia} onChange={e=>setMateria(e.target.value)}><option value="">Todas</option>{materias.map(m=><option key={m}>{m}</option>)}</select></label></div>
              <p className="perfil-academico-ayuda">Una misma pregunta puede aparecer en varios intentos. Cuando hay pocas preguntas distintas, el resultado es provisional.</p>
              {!temas.length ? <p>Todavía no hay resultados por temas.</p> : (
                <div className="perfil-grupos-temas">
                  {materias.filter(m=>!materia || m===materia).map(m=><section key={m} className="perfil-grupo-temas"><h3>{m}</h3><div className="perfil-academico-temas">
                  {temasVisibles.filter(t=>t.area===m).map(t => (
                    <article key={t.idTema} className="perfil-academico-tema">
                      <div className="perfil-academico-fila"><div><small>{t.area}</small><h3>{t.tema}</h3></div><strong>{porcentajeTexto(t.porcentajeAciertos)}</strong></div>
                      <p>{t.correctas} correctas de {t.totalPreguntas} registros · {t.preguntasDistintas} pregunta(s) distinta(s)</p>
                      <span className="perfil-academico-etiqueta">{textosDiagnostico[t.diagnostico] || t.diagnostico}</span>
                      <p className="perfil-academico-sugerencia">{sugerencia(t)}</p>
                    </article>
                  ))}</div></section>)}
                </div>
              )}
            </section>}

            {tab === "refuerzo" && <section className="perfil-academico-seccion perfil-academico-recomendaciones">
              <h2>¿Qué puedo practicar ahora?</h2>
              {temasPrioritarios.length ? (
                <p>Según los registros disponibles, podrías comenzar por <strong>{temasPrioritarios.slice(0, 3).map(t => t.tema.toLowerCase()).join(", ")}</strong>. Son sugerencias preliminares, no conclusiones definitivas.</p>
              ) : <p>Cuando completes actividades, aquí aparecerán temas sugeridos para practicar.</p>}
              <button type="button" onClick={abrirKairos}><Icono nombre="KAIROS"/> Conversar con KAIROS</button>
              <Refuerzo auth={autorizacion} diagnostico={diagnostico?.temas||[]} />
            </section>}
          </>
        )}
      </main>
    </div>
  );
}
