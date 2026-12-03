import { useEffect, useRef, useState } from "react";
import ReactMarkdown from "react-markdown";
import remarkMath from "remark-math";
import rehypeKatex from "rehype-katex";
import "katex/dist/katex.min.css";
import "./Kairos.css";

const API = "http://localhost:8081";

// Gemini puede devolver ecuaciones con delimitadores de LaTeX distintos.
// remark-math reconoce mejor las ecuaciones de bloque cuando $$ queda
// en líneas independientes. No modificamos la conversación original.
function prepararMatematicas(contenido) {
  if (typeof contenido !== "string") return "";
  return contenido
    // Convertir delimitadores LaTeX frecuentes a los que reconoce remark-math.
    .replace(/\\\[([\s\S]*?)\\\]/g, (_, formula) => `\n\n$$\n${formula.trim()}\n$$\n\n`)
    .replace(/\\\(([\s\S]*?)\\\)/g, (_, formula) => `$${formula.trim()}$`)
    // El modelo suele escribir $$ecuación$$ dentro de un párrafo.
    // KaTeX necesita el bloque matemático separado del texto.
    .replace(/(?<!\\)\$\$([\s\S]*?)(?<!\\)\$\$/g, (_, formula) => `\n\n$$\n${formula.trim()}\n$$\n\n`)
    // Quitar espacios repetidos creados al normalizar bloques.
    .replace(/\n{4,}/g, "\n\n\n");
}


const EJEMPLOS = [
  "Explícame cómo sumar fracciones paso a paso.",
  "¿Cómo puedo comprender mejor un texto?",
  "¿Qué son los números primos?",
];

export default function Kairos({ autorizacion, nombre, volver }) {
  const [mensajes, setMensajes] = useState([]);
  const [pregunta, setPregunta] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState("");
  const abortadorRef = useRef(null);
  const enviandoRef = useRef(false);
  const mensajesRef = useRef([]);
  const idRef = useRef(0);
  const finRef = useRef(null);

  function actualizarMensajes(lista) {
    mensajesRef.current = lista;
    setMensajes(lista);
  }

  useEffect(() => {
    return () => abortadorRef.current?.abort();
  }, []);

  useEffect(() => {
    finRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [mensajes, enviando]);

  async function consultarKairos(texto, idExistente = null) {
    if (!texto.trim() || enviandoRef.current) return;
    enviandoRef.current = true;
    setEnviando(true);
    setError("");

    // Enviar solo intercambios completos, nunca mensajes fallidos o pendientes.
    const anteriores = mensajesRef.current;
    const historial = anteriores
      .filter((m) => m.estado === "ok")
      .slice(-12)
      .map((m) => ({ rol: m.rol, texto: m.texto }));

    const id = idExistente ?? `usuario-${++idRef.current}`;
    if (idExistente) {
      actualizarMensajes(anteriores.map((m) =>
        m.id === id ? { ...m, estado: "pendiente" } : m
      ));
    } else {
      actualizarMensajes([
        ...anteriores,
        { id, rol: "usuario", texto, estado: "pendiente" },
      ]);
    }

    const controlador = new AbortController();
    abortadorRef.current = controlador;

    try {
      const respuesta = await fetch(`${API}/api/kairos/preguntar`, {
        method: "POST",
        headers: {
          Authorization: autorizacion,
          "Content-Type": "application/json",
          Accept: "application/json",
        },
        body: JSON.stringify({ pregunta: texto, historial }),
        signal: controlador.signal,
      });

      if (!respuesta.ok) {
        if (respuesta.status === 401 || respuesta.status === 403) {
          throw new Error("Tu sesión expiró o no tiene permiso. Vuelve a iniciar sesión.");
        }
        if (respuesta.status === 429) {
          throw new Error("Kairos alcanzó temporalmente su límite de consultas. Inténtalo más tarde.");
        }
        if (respuesta.status === 502 || respuesta.status === 503) {
          throw new Error("Kairos no pudo obtener una respuesta en este momento. Puedes reintentar este mensaje.");
        }
        throw new Error(`Kairos no pudo responder (HTTP ${respuesta.status}).`);
      }

      const datos = await respuesta.json();
      if (typeof datos.respuesta !== "string" || !datos.respuesta.trim()) {
        throw new Error("Kairos devolvió una respuesta vacía.");
      }

      actualizarMensajes([
        ...mensajesRef.current.map((m) =>
          m.id === id ? { ...m, estado: "ok" } : m
        ),
        {
          id: `kairos-${++idRef.current}`,
          rol: "kairos",
          texto: datos.respuesta,
          estado: "ok",
        },
      ]);
    } catch (err) {
      if (err.name !== "AbortError") {
        actualizarMensajes(mensajesRef.current.map((m) =>
          m.id === id ? { ...m, estado: "error" } : m
        ));
        setError(err instanceof TypeError
          ? "No se pudo conectar con Spring Boot (puerto 8081)."
          : err.message);
      }
    } finally {
      if (abortadorRef.current === controlador) abortadorRef.current = null;
      enviandoRef.current = false;
      setEnviando(false);
    }
  }

  function enviar(evento) {
    evento?.preventDefault();
    if (!pregunta.trim() || enviandoRef.current) return;
    const texto = pregunta.trim();
    setPregunta("");
    consultarKairos(texto);
  }

  function reintentar(mensaje) {
    if (enviandoRef.current) return;
    consultarKairos(mensaje.texto, mensaje.id);
  }

  return (
    <div className="kairos-pagina">
      <header className="kairos-barra">
        <strong>🎓 SmartIA 2.0</strong>
        <button type="button" onClick={volver} className="kairos-volver">
          ← Volver al dashboard
        </button>
      </header>

      <main className="kairos-contenedor">
        <div className="kairos-encabezado">
          <span className="kairos-etiqueta">TUTOR EDUCATIVO INTELIGENTE</span>
          <h1>🤖 Kairos</h1>
          <p>Hola, {nombre || "estudiante"}. ¿Qué aprendemos hoy?</p>
        </div>

        <section className="kairos-panel" aria-label="Conversación con Kairos">
          <div className="kairos-conversacion" aria-live="polite">
            {mensajes.length === 0 && (
              <div className="kairos-bienvenida">
                <div className="kairos-bot-icono">🤖</div>
                <h2>¿Con qué tema empezamos?</h2>
                <p>Puedes preguntarme sobre matemáticas o comprensión lectora.</p>
                <div className="kairos-ejemplos">
                  {EJEMPLOS.map((ejemplo) => (
                    <button key={ejemplo} type="button" onClick={() => setPregunta(ejemplo)}>
                      {ejemplo}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {mensajes.map((mensaje) => (
              <div
                key={mensaje.id}
                className={`kairos-mensaje ${mensaje.rol === "usuario" ? "kairos-mio" : "kairos-ia"}`}
              >
                <span className="kairos-autor">
                  {mensaje.rol === "usuario" ? "Tú" : "🤖 Kairos"}
                </span>
                <div className="kairos-texto">
                  {mensaje.rol === "kairos" ? (
                    <ReactMarkdown remarkPlugins={[[remarkMath, { singleDollarTextMath: true }]]} rehypePlugins={[rehypeKatex]}>
                      {prepararMatematicas(mensaje.texto)}
                    </ReactMarkdown>
                  ) : mensaje.texto}
                </div>
                {mensaje.estado === "error" && (
                  <button
                    type="button"
                    className="kairos-reintentar"
                    onClick={() => reintentar(mensaje)}
                    disabled={enviando}
                  >
                    ↻ Reintentar este mensaje
                  </button>
                )}
              </div>
            ))}

            {enviando && (
              <div className="kairos-mensaje kairos-ia" role="status">
                <span className="kairos-autor">🤖 Kairos</span>
                <div className="kairos-texto">Preparando una explicación...</div>
              </div>
            )}
            <div ref={finRef} />
          </div>

          {error && <div className="kairos-error" role="alert">{error}</div>}

          <form className="kairos-form" onSubmit={enviar}>
            <label htmlFor="kairos-pregunta">Escribe tu pregunta</label>
            <div className="kairos-form-fila">
              <textarea
                id="kairos-pregunta"
                value={pregunta}
                onChange={(e) => setPregunta(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
                    e.preventDefault();
                    enviar();
                  }
                }}
                placeholder="Ejemplo: ¿Qué es un número primo?"
                maxLength={2000}
                rows={2}
                disabled={enviando}
              />
              <button type="submit" disabled={enviando || !pregunta.trim()}>
                {enviando ? "Consultando..." : "Enviar"}
              </button>
            </div>
            <small>
              Enter para enviar · Shift + Enter para otra línea · Kairos recuerda los últimos mensajes
              mientras esta pantalla permanezca abierta.
            </small>
          </form>
        </section>
      </main>
    </div>
  );
}
