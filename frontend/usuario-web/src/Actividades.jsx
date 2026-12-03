import Revision from './Revision';
import ImagenPractica from './ImagenPractica';
import { apiFetch } from './sesion';

import { useEffect, useRef, useState } from "react";
import "./Actividades.css";

const API = "";

async function solicitar(ruta, autorizacion, opciones = {}) {
  const respuesta = await apiFetch(`${API}${ruta}`, {
    ...opciones,
    headers: {
      Accept: "application/json",
      ...(opciones.body
        ? { "Content-Type": "application/json" }
        : {}),
      ...(autorizacion
        ? { Authorization: autorizacion }
        : {}),
      ...opciones.headers,
    },
  });

  if (!respuesta.ok) {
    let mensaje = `Error HTTP ${respuesta.status}`;

    try {
      const dato = await respuesta.json();
      mensaje =
        dato.message ||
        dato.mensaje ||
        dato.detail ||
        mensaje;
    } catch {
      // Mantener mensaje HTTP.
    }

    throw new Error(mensaje);
  }

  return respuesta.status === 204
    ? null
    : respuesta.json();
}

function formatoTiempo(segundos) {
  const n = Math.max(0, Math.ceil(segundos));

  return (
    String(Math.floor(n / 60)).padStart(2, "0") +
    ":" +
    String(n % 60).padStart(2, "0")
  );
}

export default function Actividades({
  area,
  idEstudiante,
  autorizacion,
  volver,
}) {
  const esMatematicas = area === "MAT";

  // ==========================================
  // ESTADOS PRINCIPALES
  // ==========================================

  const [actividades, setActividades] = useState([]);
  const [nivelFiltro, setNivelFiltro] = useState("");
  const visibles = actividades.filter(a => !nivelFiltro || a.dificultad === nivelFiltro);
  const [actividad, setActividad] = useState(null);

  // listado, lectura, preguntas, resultado
  const [fase, setFase] = useState("listado");

  // cargando, pregunta, pausa
  const [paso, setPaso] = useState("cargando");

  const [idIntento, setIdIntento] = useState(null);
  const [preguntas, setPreguntas] = useState([]);
  const [preguntaActual, setPreguntaActual] = useState(null);
  const [seleccion, setSeleccion] = useState(null);

  const [resultado, setResultado] = useState(null);
  const [fechaLimite, setFechaLimite] = useState(null);
  const [restante, setRestante] = useState(0);

  const [cargando, setCargando] = useState(true);
  const [ocupado, setOcupado] = useState(false);
  const [error, setError] = useState("");

  const [aviso, setAviso] = useState("");
  const [motivoPausa, setMotivoPausa] = useState(
    "Listo para comenzar."
  );

  const abriendoRef = useRef(false);
  const sincronizandoRef = useRef(false);
  const enviandoRef = useRef(false);
  const lecturaRef = useRef(false);

  const faseRef = useRef(fase);
  const pasoRef = useRef(paso);
  const preguntaRef = useRef(preguntaActual);

  const penalizacionRef = useRef(null);

  faseRef.current = fase;
  pasoRef.current = paso;
  preguntaRef.current = preguntaActual;

  const pregunta = preguntas.find(
    (p) => p.idPregunta === preguntaActual
  );

  const numeroPregunta = preguntas.findIndex(
    (p) => p.idPregunta === preguntaActual
  );

  function mostrarPausa(mensaje) {
    preguntaRef.current = null;
    pasoRef.current = "pausa";

    setPreguntaActual(null);
    setSeleccion(null);
    setFechaLimite(null);
    setRestante(0);

    setMotivoPausa(mensaje);
    setPaso("pausa");
  }

  // ==========================================
  // 1. CATALOGO
  // ==========================================

  useEffect(() => {
    const controller = new AbortController();

    async function cargar() {
      setCargando(true);
      setError("");

      try {
        const datos = await solicitar(
          "/api/actividades",
          null,
          { signal: controller.signal }
        );

        if (controller.signal.aborted) return;

        const filtradas = datos.filter((a) => {
          const nombre = (a.area || "").toLowerCase();

          return esMatematicas
            ? nombre.includes("matemat")
            : nombre.includes("lectora");
        });

        setActividades(filtradas);
      } catch (e) {
        if (e.name !== "AbortError") {
          setError(e.message);
        }
      } finally {
        if (!controller.signal.aborted) {
          setCargando(false);
        }
      }
    }

    cargar();

    return () => controller.abort();
  }, [esMatematicas]);

  // En practicas no corre un cronometro visual ni hay limite de lectura.

  // ==========================================
  // 3. MOSTRAR RESULTADO
  // ==========================================

  async function finalizarIntento(intentoId) {
    try {
      await solicitar(
        `/api/actividades/intentos/${intentoId}/finalizar`,
        autorizacion,
        { method: "POST" }
      );
    } catch {
      // Recuperar resultado si ya fue finalizado.
    }

    const datos = await solicitar(
      `/api/actividades/intentos/${intentoId}/resultado`,
      autorizacion
    );

    setResultado(datos);
    setPreguntaActual(null);
    preguntaRef.current = null;
    setFechaLimite(null);
    setFase("resultado");
  }

  // ==========================================
  // 4. CONSULTAR CONTROL DEL SERVIDOR
  //
  // Nunca inicia automáticamente otra pregunta
  // si ya hubo preguntas anteriores.
  // ==========================================

  async function sincronizar(
    intentoId,
    listaPreguntas,
    iniciarPrimera = false,
    avanzarAutomatico = false
  ) {
    if (
      !intentoId ||
      sincronizandoRef.current ||
      document.visibilityState === "hidden"
    ) {
      return;
    }

    sincronizandoRef.current = true;
    setOcupado(true);
    setPaso("cargando");

    try {
      let control = await solicitar(
        `/api/actividades/intentos/${intentoId}/control`,
        autorizacion
      );

      let anteriores = control.preguntas || [];

      // Solamente comenzar automáticamente si
      // todavía no se inició ninguna pregunta.
      if (
        control.preguntaActual == null &&
        anteriores.length === 0 &&
        iniciarPrimera &&
        document.visibilityState === "visible"
      ) {
        control = await solicitar(
          `/api/actividades/intentos/${intentoId}/control/iniciar`,
          autorizacion,
          { method: "POST" }
        );
      }

      // Solo avanzar al confirmar una respuesta o al retomar una práctica.
      // El servidor sigue siendo la autoridad sobre la pregunta activa.
      if (avanzarAutomatico && control.preguntaActual == null &&
          listaPreguntas.length > 0 &&
          anteriores.filter(p => ["RESPONDIDA", "VENCIDA", "PENALIZADA"].includes(p.estado)).length < listaPreguntas.length &&
          document.visibilityState === "visible") {
        control = await solicitar(
          `/api/actividades/intentos/${intentoId}/control/iniciar`,
          autorizacion, { method: "POST" }
        );
      }
      anteriores = control.preguntas || [];

      if (
        control.preguntaActual != null &&
        document.visibilityState === "visible"
      ) {
        const actual = control.preguntas.find(
          (p) =>
            p.idPregunta === control.preguntaActual
        );

        const segundos = Math.max(
          0,
          Number(actual?.segundosRestantes) || 0
        );

        preguntaRef.current = control.preguntaActual;
        pasoRef.current = "pregunta";

        setPreguntaActual(control.preguntaActual);
        setSeleccion(null);
        setRestante(segundos);

        setFechaLimite(null);

        setPaso("pregunta");
        setAviso("");
        return;
      }

      if (control.preguntaActual != null) {
        // Si se ocultó durante la solicitud,
        // no mostrar ni habilitar la pregunta.
        mostrarPausa(
          "Verificando el estado de la pregunta."
        );
        return;
      }

      // Si todas las preguntas tienen un estado
      // definitivo, finalizar el intento.
      const terminadas = anteriores.filter(
        (p) =>
          ["RESPONDIDA", "VENCIDA", "PENALIZADA"]
            .includes(p.estado)
      );

      if (
        listaPreguntas.length > 0 &&
        terminadas.length === listaPreguntas.length
      ) {
        await finalizarIntento(intentoId);
        return;
      }

      const ultima = anteriores.at(-1);

      if (ultima?.estado === "PENALIZADA") {
        mostrarPausa(
          "La pregunta anterior fue penalizada con 0 puntos. " +
          "Los puntos de las demás preguntas se conservan."
        );
      } else if (ultima?.estado === "VENCIDA") {
        mostrarPausa(
          "Se agotó el tiempo de la pregunta anterior. " +
          "Recibió 0 puntos."
        );
      } else if (ultima?.estado === "RESPONDIDA") {
        mostrarPausa("Respuesta registrada.");
      } else {
        mostrarPausa("Inicia la siguiente pregunta cuando quieras.");
      }
    } catch (e) {
      setError(
        "No se pudo recuperar el cuestionario: " +
        e.message
      );

      mostrarPausa(
        "No se pudo comprobar el estado. " +
        "Puedes intentar continuar."
      );
    } finally {
      sincronizandoRef.current = false;
      setOcupado(false);
    }
  }

  // ==========================================
  // 5. CARGAR PREGUNTAS
  // ==========================================

  async function abrirPreguntas(intentoId) {
    const datos = await solicitar(
      `/api/actividades/intentos/${intentoId}/preguntas`,
      autorizacion
    );

    setPreguntas(datos);
    setFase("preguntas");

    preguntaRef.current = null;
    setPreguntaActual(null);
    setSeleccion(null);
    setFechaLimite(null);

    await sincronizar(intentoId, datos, true, true);
  }

  // ==========================================
  // 6. ABRIR O CONTINUAR ACTIVIDAD
  // ==========================================

  async function abrirActividad(item) {
    if (abriendoRef.current) return;

    abriendoRef.current = true;
    setOcupado(true);
    setError("");
    setAviso("");

    try {
      const activo = await solicitar(
        `/api/actividades/${item.idActividad}/activo?idEstudiante=${idEstudiante}`,
        autorizacion
      );

      let intentoId = activo.idIntentoActividad;

      if (!intentoId) {
        const nuevo = await solicitar(
          "/api/actividades/intentos",
          autorizacion,
          {
            method: "POST",
            body: JSON.stringify({
              idEstudiante,
              idActividad: item.idActividad,
            }),
          }
        );

        intentoId = nuevo.idIntentoActividad;
      }

      if (!intentoId) {
        throw new Error(
          "No se pudo obtener el ID del intento."
        );
      }

      const estado = await solicitar(
        `/api/actividades/intentos/${intentoId}/estado`,
        autorizacion
      );

      setActividad(item);
      setIdIntento(intentoId);
      setResultado(null);

      if (
        estado.lectura &&
        !estado.lecturaFinalizada
      ) {
        const segundos = Math.max(
          0,
          Number(estado.segundosRestantes) || 0
        );

        setFechaLimite(
          Date.now() + segundos * 1000
        );

        setRestante(segundos);
        setFase("lectura");
      } else {
        await abrirPreguntas(intentoId);
      }
    } catch (e) {
      setError(e.message);
    } finally {
      abriendoRef.current = false;
      setOcupado(false);
    }
  }

  // ==========================================
  // 7. FINALIZAR ETAPA DE LECTURA
  // ==========================================

  async function terminarLectura() {
    if (!idIntento || lecturaRef.current) return;

    lecturaRef.current = true;
    setOcupado(true);
    setError("");

    try {
      await solicitar(
        `/api/actividades/intentos/${idIntento}/finalizar-lectura`,
        autorizacion,
        { method: "POST" }
      );

      await abrirPreguntas(idIntento);
    } catch (e) {
      setError(
        "No se pudo cerrar la lectura: " + e.message
      );
    } finally {
      lecturaRef.current = false;
      setOcupado(false);
    }
  }

  function confirmarLectura() {
    if (ocupado) return;
    // La etapa se registra en el servidor, pero el estudiante
    // puede consultar el texto nuevamente durante su practica.
    terminarLectura();
  }

  function consultarTexto() {
    if (!actividad?.contenidoLectura || ocupado) return;
    setFase("consulta");
  }

  // ==========================================
  // 8. SELECCIONAR RESPUESTA
  //
  // Solo selecciona. No envía todavía.
  // ==========================================

  function seleccionarOpcion(idOpcion) {
    if (
      pasoRef.current !== "pregunta" ||
      ocupado
    ) {
      return;
    }

    setSeleccion(idOpcion);
  }

  // ==========================================
  // 9. CONFIRMAR RESPUESTA
  // ==========================================

  async function confirmarRespuesta() {
    const idPregunta = preguntaRef.current;

    if (
      enviandoRef.current ||
      ocupado ||
      idPregunta == null ||
      seleccion == null
    ) {
      return;
    }

    enviandoRef.current = true;
    setOcupado(true);
    setError("");

    try {
      const control = await solicitar(
        `/api/actividades/intentos/${idIntento}/control/${idPregunta}/responder`,
        autorizacion,
        {
          method: "POST",
          body: JSON.stringify({
            idPregunta,
            idOpcion: seleccion,
          }),
        }
      );

      const estado = control.preguntas.find(
        (p) => p.idPregunta === idPregunta
      );

      if (estado?.estado === "VENCIDA") {
        mostrarPausa(
          "Se agotó el tiempo antes de confirmar. " +
          "Esta pregunta recibió 0 puntos."
        );
      } else if (estado?.estado === "PENALIZADA") {
        mostrarPausa(
          "Esta pregunta fue penalizada con 0 puntos."
        );
      } else {
        mostrarPausa(
          "Tu respuesta fue registrada correctamente."
        );
      }

      await sincronizar(idIntento, preguntas, false, estado?.estado === "RESPONDIDA");
    } catch (e) {
      setError(
        "No se pudo confirmar la respuesta: " +
        e.message
      );

      // Consultar el servidor antes de intentar
      // responder otra vez.
      await sincronizar(idIntento, preguntas);
    } finally {
      enviandoRef.current = false;
      setOcupado(false);
    }
  }

  // ==========================================
  // 10. ACEPTAR Y COMENZAR SIGUIENTE PREGUNTA
  // ==========================================

  async function continuarPregunta() {
    if (
      ocupado ||
      sincronizandoRef.current ||
      !idIntento ||
      document.visibilityState === "hidden"
    ) {
      return;
    }

    setOcupado(true);
    setError("");

    try {
      // Consultar antes de iniciar: esto evita
      // empezar dos preguntas si se recargó.
      let control = await solicitar(
        `/api/actividades/intentos/${idIntento}/control`,
        autorizacion
      );

      if (control.preguntaActual == null) {
        control = await solicitar(
          `/api/actividades/intentos/${idIntento}/control/iniciar`,
          autorizacion,
          { method: "POST" }
        );
      }

      // El servidor puede devolver una pregunta
      // activa o indicar que ya acabaron todas.
      if (control.preguntaActual == null) {
        await finalizarIntento(idIntento);
      } else {
        const actual = control.preguntas.find(
          (p) =>
            p.idPregunta === control.preguntaActual
        );

        const segundos = Math.max(
          0,
          Number(actual?.segundosRestantes) || 0
        );

        preguntaRef.current = control.preguntaActual;
        pasoRef.current = "pregunta";

        setPreguntaActual(control.preguntaActual);
        setSeleccion(null);
        setRestante(segundos);
        setFechaLimite(null);

        setPaso("pregunta");
        setAviso("");
      }
    } catch (e) {
      setError(
        "No se pudo continuar: " + e.message
      );
    } finally {
      setOcupado(false);
    }
  }

  // Prácticas libres: no hay vencimiento ni penalización por pestaña.

  // ==========================================
  // 13. VOLVER AL LISTADO
  // ==========================================

  function volverAlListado() {
    if (ocupado) return;

    setActividad(null);
    setFase("listado");
    setPaso("cargando");

    setIdIntento(null);
    setPreguntas([]);
    setPreguntaActual(null);
    preguntaRef.current = null;

    setSeleccion(null);
    setResultado(null);
    setFechaLimite(null);
    setRestante(0);

    setError("");
    setAviso("");
  }

  // ==========================================
  // 14. INTERFAZ
  // ==========================================

  return (
    <div className="actividad-pagina">
      <header className="actividad-header">
        <strong>SmartIA 2.0</strong>

        <button
          onClick={volver}
          disabled={ocupado}
        >
          Volver al dashboard
        </button>
      </header>

      <main className="actividad-contenido">
        <div className="actividad-titulo">
          <span>ÁREA DE APRENDIZAJE</span>

          <h1>
            {esMatematicas
              ? "Matemáticas"
              : "Comprensión lectora"}
          </h1>

          <p>
            Practica, responde y consulta tus resultados.
          </p>
        </div>

        {error && (
          <div
            className="actividad-error"
            role="alert"
          >
            {error}
          </div>
        )}

        {aviso && (
          <div
            style={{
              background: "var(--sm-bg-fff3d6,#fff0de)",
              padding: 16,
              borderRadius: 12,
              marginBottom: 20,
              color: "var(--sm-fg-875c10,#805018)",
            }}
          >
            {aviso}
          </div>
        )}

        {/* LISTADO */}

        {fase === "listado" && (
          <section>
            <h2>Actividades disponibles</h2>

            {cargando && (
              <p>Cargando actividades...</p>
            )}

            {!cargando && !error && actividades.length === 0 && <p role="status">Todavía no hay actividades disponibles en esta área.</p>}
            <label className="actividad-filtro-nivel">Dificultad <select value={nivelFiltro} onChange={e=>setNivelFiltro(e.target.value)}><option value="">Todas</option><option value="BASICO">Básico</option><option value="INTERMEDIO">Intermedio</option><option value="AVANZADO">Avanzado</option></select></label>
            {!cargando && actividades.length > 0 && visibles.length === 0 && <p>No hay actividades de este nivel.</p>}
            <div className="actividad-lista">
              {visibles.map((item) => (
                <article
                  className="actividad-tarjeta"
                  key={item.idActividad}
                >
                  <span className="actividad-nivel">
                    {{BASICO:"Básico",INTERMEDIO:"Intermedio",AVANZADO:"Avanzado"}[item.dificultad] || item.dificultad}
                  </span>

                  <h3>{item.titulo}</h3>
                  <p>{item.descripcion}</p>

                  <button
                    onClick={() =>
                      abrirActividad(item)
                    }
                    disabled={ocupado}
                  >
                    Comenzar / continuar
                  </button>
                </article>
              ))}
            </div>
          </section>
        )}

        {/* LECTURA */}

        {(fase === "lectura" || fase === "consulta") && (
          <section className="actividad-cuestionario">
            <h2>{actividad?.titulo}</h2>
            <p>Lee a tu ritmo. Puedes consultar este texto mientras realizas la práctica.</p>
            <div className="lectura-contenido">
              <h3>Texto de lectura</h3>
              <p>{actividad?.contenidoLectura}</p>
              <ImagenPractica tipo="lectura" id={actividad?.idActividad} alt="Imagen de apoyo a la lectura"/>
            </div>
            {fase === "lectura" ? (
              <button className="actividad-primario" onClick={confirmarLectura} disabled={ocupado} style={{marginTop:20}}>
                Ir a las preguntas
              </button>
            ) : (
              <button className="actividad-primario" onClick={() => setFase("preguntas")} style={{marginTop:20}}>
                Volver al cuestionario
              </button>
            )}
            <button className="actividad-cancelar" onClick={volverAlListado} disabled={ocupado}>
              Volver a actividades
            </button>
          </section>
        )}

        {/* CUESTIONARIO */}

        {fase === "preguntas" && (
          <section className="actividad-cuestionario">

            {/* PANTALLA DE TRANSICIÓN */}

            {paso === "pausa" && (
              <div
                style={{
                  textAlign: "center",
                  padding: "30px 15px",
                }}
              >
                <h2>Continuar práctica</h2>
                <p role="status">{motivoPausa}</p>


                <button
                  className="actividad-primario"
                  onClick={continuarPregunta}
                  disabled={ocupado}
                  style={{
                    padding: "15px 26px",
                    marginTop: 12,
                  }}
                >
                  Continuar
                </button>
              </div>
            )}

            {/* CARGA */}

            {paso === "cargando" && (
              <p>
                Comprobando el estado
                del cuestionario...
              </p>
            )}

            {/* PREGUNTA ACTIVA */}

            {paso === "pregunta" && pregunta && (
              <>
                <div className="actividad-progreso">
                  <div>
                    <strong>
                      {actividad?.titulo}
                    </strong>

                    <p>
                      Pregunta {numeroPregunta + 1}
                      {" "}de {preguntas.length}
                    </p>
                  </div>

                </div>

                <div className="actividad-barra" role="progressbar" aria-label="Progreso de la práctica" aria-valuemin={0} aria-valuemax={preguntas.length} aria-valuenow={numeroPregunta + 1}>
                  <div style={{width: `${100 * (numeroPregunta + 1) / preguntas.length}%`}} />
                </div>
                <div className="actividad-pregunta">
                  <span className="actividad-puntos">
                    {pregunta.puntos} puntos
                  </span>

                  <h2>{pregunta.enunciado}</h2>
                  <ImagenPractica id={pregunta.idPregunta}/>

                  <div className="actividad-opciones">
                    {pregunta.opciones.map((opcion) => {
                      const elegida =
                        Number(seleccion) ===
                        Number(opcion.idOpcion);

                      return (
                        <button
                          type="button"
                          key={opcion.idOpcion}
                          disabled={ocupado}
                          onClick={() =>
                            seleccionarOpcion(
                              opcion.idOpcion
                            )
                          }
                          style={{
                            display: "block",
                            width: "100%",
                            textAlign: "left",
                            marginBottom: 12,
                            padding: 18,
                            borderRadius: 10,
                            border: elegida
                              ? "2px solid var(--sm-line-9c482c,#43358c)"
                              : "1px solid var(--linea-opcion,#ded9e8)",
                            background: elegida
                              ? "var(--sm-opcion-elegida,#ded9e8)"
                              : "var(--sm-bg-white,#ffffff)",
                            cursor: ocupado
                              ? "wait"
                              : "pointer",
                          }}
                        >
                          {elegida ? "✓ " : ""}
                          {opcion.texto}
                        </button>
                      );
                    })}
                  </div>
                </div>

              </>
            )}

            <div className="actividad-acciones-pregunta-final">
              {actividad?.contenidoLectura && (
                <button className="actividad-secundario" type="button" onClick={consultarTexto} disabled={ocupado}>
                  Volver a leer el texto
                </button>
              )}
              {paso === "pregunta" && pregunta && (
                <button
                  type="button"
                  className="actividad-primario"
                  onClick={confirmarRespuesta}
                  disabled={ocupado || seleccion == null}
                >
                  {ocupado ? "Guardando..." : "Confirmar respuesta"}
                </button>
              )}
            </div>
            <button
              className="actividad-cancelar"
              onClick={volverAlListado}
              disabled={ocupado}
            >
              Volver a actividades
            </button>
          </section>
        )}

        {/* RESULTADO */}

        {fase === "resultado" && (
          <section className="actividad-tarjeta resultado-local">
            <h2>Actividad finalizada</h2>

            <div className="resumen-resultados">
              <div className="dato-resultado">
                <strong>Puntaje</strong>
                <span>{resultado?.puntaje}</span>
              </div>

              <div className="dato-resultado">
                <strong>Correctas</strong>
                <span>
                  {resultado?.correctas} de{" "}
                  {resultado?.totalPreguntas}
                </span>
              </div>

              <div className="dato-resultado">
                <strong>Porcentaje de aciertos</strong>
                <span>
                  {resultado?.porcentajeAciertos}%
                </span>
              </div>

              <div className="dato-resultado">
                <strong>Resultado</strong>
                <span>{Number(resultado?.porcentajeAciertos || 0) >= 70
                  ? "Aprobado" : "Desaprobado"}</span>
              </div>
            </div>

            <div className="smartia-revision actividad-revision">
              <Revision tipo="practica" id={idIntento} auth={autorizacion}/>
            </div>
            <button className="actividad-primario" onClick={volverAlListado}>
              Volver a actividades
            </button>
          </section>
        )}
      </main>
    </div>
  );
}
