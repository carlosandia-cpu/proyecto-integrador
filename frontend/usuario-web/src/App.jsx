import { useState } from "react";
import Actividades from "./Actividades";
import Concursos from "./Concursos";
import Kairos from "./Kairos";
import PerfilAcademico from "./PerfilAcademico";
import "./App.css";

const API = "http://localhost:8081";

const modulos = [
  {
    icono: "📐",
    titulo: "Matemáticas",
    descripcion: "Practica ejercicios y fortalece tus habilidades.",
    area: "MAT",
    boton: "Abrir actividades",
  },
  {
    icono: "📖",
    titulo: "Comprensión lectora",
    descripcion: "Mejora tu lectura y comprensión de textos.",
    area: "LECT",
    boton: "Abrir actividades",
  },
  {
    icono: "🏆",
    titulo: "Concursos",
    descripcion:
      "Participa en competencias académicas con otros estudiantes.",
    area: "CONCURSOS",
    boton: "Ver concursos",
  },
  {
    icono: "🤖",
    titulo: "Kairos IA",
    descripcion: "Consulta tus dudas con tu tutor educativo inteligente.",
    area: "KAIROS",
    boton: "Hablar con Kairos",
  },
  {
    icono: "📊",
    titulo: "Mis resultados",
    descripcion: "Consulta tu rendimiento académico.",
    area: "PERFIL",
    boton: "Ver mi perfil",
  },
];

function crearBasicAuth(correo, clave) {
  const bytes = new TextEncoder().encode(
    `${correo}:${clave}`
  );

  const texto = Array.from(
    bytes,
    (byte) => String.fromCharCode(byte)
  ).join("");

  return `Basic ${btoa(texto)}`;
}

// Navegacion disponible tambien dentro de cada modulo.
const destinosEstudiante = [
  { id: null, etiqueta: "🏠 Inicio" },
  { id: "MAT", etiqueta: "📐 Matemáticas" },
  { id: "LECT", etiqueta: "📖 Lectura" },
  { id: "CONCURSOS", etiqueta: "🏆 Concursos" },
  { id: "PERFIL", etiqueta: "📊 Mi perfil" },
  { id: "KAIROS", etiqueta: "🤖 Kairos" },
];

function BarraNavegacionModulos({ actual, navegar }) {
  return (
    <nav className="navegacion-modulos" aria-label="Cambiar de módulo">
      <span className="navegacion-modulos-titulo">Ir a:</span>
      <div className="navegacion-modulos-enlaces">
        {destinosEstudiante.map((destino) => (
          <button
            type="button"
            key={destino.id ?? "INICIO"}
            aria-current={actual === destino.id ? "page" : undefined}
            className={"navegacion-modulos-enlace" + (actual === destino.id ? " seleccionado" : "")}
            onClick={() => navegar(destino.id)}
          >
            {destino.etiqueta}
          </button>
        ))}
      </div>
    </nav>
  );
}

function App() {
  const [correo, setCorreo] = useState("");
  const [clave, setClave] = useState("");

  const [usuario, setUsuario] = useState(null);
  const [autorizacion, setAutorizacion] = useState("");
  const [vista, setVista] = useState(null);
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState("");

  // Iniciar sesión con la autenticación de Spring Boot.
  async function iniciarSesion(evento) {
    evento.preventDefault();

    setCargando(true);
    setError("");

    try {
      const auth = crearBasicAuth(
        correo.trim(),
        clave
      );

      const respuesta = await fetch(
        `${API}/api/usuarios/me`,
        {
          method: "GET",
          headers: {
            Authorization: auth,
            Accept: "application/json",
          },
        }
      );

      if (respuesta.status === 401) {
        throw new Error(
          "Correo o contraseña incorrectos."
        );
      }

      if (!respuesta.ok) {
        throw new Error(
          "No se pudo iniciar sesión."
        );
      }

      const datos = await respuesta.json();
      const rol = datos.rol?.toUpperCase();

      if (
        rol !== "ESTUDIANTE" &&
        rol !== "DOCENTE"
      ) {
        throw new Error(
          "Este rol todavía no tiene una interfaz disponible."
        );
      }

      setUsuario({
        ...datos,
        rol,
      });

      // Credencial temporal, conservada solo en memoria.
      // No se guarda en localStorage ni sessionStorage.
      setAutorizacion(auth);

      setClave("");
      setVista(null);
    } catch (err) {
      setError(
        err instanceof TypeError
          ? "No se pudo conectar con Spring Boot."
          : err.message
      );
    } finally {
      setCargando(false);
    }
  }

  // Cerrar sesión y limpiar los datos de autenticación.
  function cerrarSesion() {
    setUsuario(null);
    setAutorizacion("");
    setCorreo("");
    setClave("");
    setVista(null);
    setError("");
  }

  // Navegar directamente entre modulos sin pasar por el dashboard.
  function navegarA(destino) {
    if (destino === vista) return;
    // Los temporizadores de concursos son controlados por el servidor.
    // Salir de una pregunta no congela ni reinicia su tiempo.
    setVista(destino);
    window.scrollTo(0, 0);
  }

  // La barra de navegación está disponible en TODAS las vistas del estudiante.
  if (usuario?.rol === "ESTUDIANTE" && vista) {
    let contenido = null;

    if (vista === "PERFIL") {
      contenido = (
        <PerfilAcademico
          usuario={usuario}
          autorizacion={autorizacion}
          volver={() => navegarA(null)}
          abrirKairos={() => navegarA("KAIROS")}
        />
      );
    } else if (vista === "KAIROS") {
      contenido = (
        <Kairos
          autorizacion={autorizacion}
          nombre={usuario.nombre}
          volver={() => navegarA(null)}
        />
      );
    } else if (vista === "CONCURSOS") {
      contenido = (
        <Concursos
          idEstudiante={usuario.idEstudiante}
          autorizacion={autorizacion}
          volver={() => navegarA(null)}
        />
      );
    } else if (vista === "MAT" || vista === "LECT") {
      contenido = (
        <Actividades
          area={vista}
          idEstudiante={usuario.idEstudiante}
          autorizacion={autorizacion}
          volver={() => navegarA(null)}
        />
      );
    }

    if (contenido) {
      return (
        <div className="vista-con-navegacion">
          <BarraNavegacionModulos actual={vista} navegar={navegarA} />
          {contenido}
        </div>
      );
    }
  }

  // Pantalla de inicio de sesión.
  if (!usuario) {
    return (
      <div className="login-page">
        <div className="login-panel">
          <div className="marca">
            <span className="marca-icono">
              🎓
            </span>

            <h1>SmartIA 2.0</h1>

            <p>
              Plataforma educativa inteligente
            </p>
          </div>

          <form
            className="login-card"
            onSubmit={iniciarSesion}
          >
            <h2>Bienvenido</h2>

            <p>
              Inicia sesión para continuar aprendiendo.
            </p>

            <label htmlFor="correo">
              Correo electrónico
            </label>

            <input
              id="correo"
              type="email"
              placeholder="correo@ejemplo.com"
              autoComplete="username"
              value={correo}
              onChange={(e) =>
                setCorreo(e.target.value)
              }
              required
            />

            <label htmlFor="clave">
              Contraseña
            </label>

            <input
              id="clave"
              type="password"
              placeholder="Ingresa tu contraseña"
              autoComplete="current-password"
              value={clave}
              onChange={(e) =>
                setClave(e.target.value)
              }
              required
            />

            {error && (
              <div className="mensaje-error">
                {error}
              </div>
            )}

            <button
              className="boton-principal"
              disabled={cargando}
            >
              {cargando
                ? "Verificando..."
                : "Iniciar sesión"}
            </button>

            <p className="nota-login">
              Acceso para estudiantes y docentes.
            </p>
          </form>
        </div>
      </div>
    );
  }

  // Determinar qué dashboard mostrar.
  const esDocente =
    usuario.rol === "DOCENTE";

  return (
    <div className="dashboard">
      {/* MENÚ LATERAL */}
      <aside className="sidebar">
        <div className="sidebar-marca">
          🎓 SmartIA 2.0
        </div>

        <nav className="sidebar-menu" aria-label="Navegación principal">
          <button type="button" className="menu-activo" onClick={() => setVista(null)}>
            🏠 Inicio
          </button>
          {!esDocente && (
            <>
              <div className="menu-info">APRENDIZAJE</div>
              <button type="button" className="menu-enlace" onClick={() => setVista("MAT")}>📐 Matemáticas</button>
              <button type="button" className="menu-enlace" onClick={() => setVista("LECT")}>📖 Comprensión lectora</button>
              <button type="button" className="menu-enlace" onClick={() => setVista("CONCURSOS")}>🏆 Concursos</button>
              <div className="menu-info">MI ESPACIO</div>
              <button type="button" className="menu-enlace" onClick={() => setVista("PERFIL")}>📊 Mi perfil académico</button>
              <button type="button" className="menu-enlace" onClick={() => setVista("KAIROS")}>🤖 Kairos IA</button>
            </>
          )}
          {esDocente && <p className="menu-info">Panel docente · Funciones en desarrollo</p>}
        </nav>

        <div className="sidebar-pie">
          Plataforma educativa inteligente
        </div>
      </aside>

      {/* CONTENIDO PRINCIPAL */}
      <div className="panel-principal">
        <header className="barra-superior">
          <div>
            <strong>SmartIA 2.0</strong>

            <span className="etiqueta-rol">
              {esDocente
                ? "Docente"
                : "Estudiante"}
            </span>
          </div>

          <button
            className="boton-salir"
            onClick={cerrarSesion}
          >
            Cerrar sesión
          </button>
        </header>

        <main className="panel-contenido">
          {/* BIENVENIDA */}
          <section className="bienvenida">
            <div>
              <span>
                PLATAFORMA EDUCATIVA
              </span>

              <h1>
                ¡Hola, {usuario.nombre}!
              </h1>

              <p>
                {esDocente
                  ? "Bienvenido a tu espacio de seguimiento académico."
                  : "Continúa aprendiendo y descubre nuevos desafíos."}
              </p>
            </div>

            <div className="bienvenida-icono">
              {esDocente ? "👨‍🏫" : "🚀"}
            </div>
          </section>

          {/* PERFIL */}
          <section className="seccion">
            <h2>Mi cuenta</h2>

            <div className="perfil-card">
              <div className="avatar">
                {usuario.nombre
                  ?.charAt(0)
                  ?.toUpperCase() || "U"}
              </div>

              <div>
                <strong>
                  {usuario.nombre}{" "}
                  {usuario.apellidos || ""}
                </strong>

                <p>{usuario.correo}</p>

                <span className="perfil-rol">
                  {usuario.rol}
                </span>
              </div>
              {!esDocente && (
                <button type="button" className="perfil-abrir" onClick={() => setVista("PERFIL")}>Ver perfil académico →</button>
              )}
            </div>
          </section>

          {/* DASHBOARD DEL ESTUDIANTE */}
          {!esDocente ? (
            <>
              <section className="seccion">
                <h2>
                  Explora SmartIA
                </h2>

                <p className="seccion-descripcion">
                  Elige una actividad, consulta tus resultados o estudia con Kairos.
                </p>

                <div className="modulos-grid">
                  {modulos.map((modulo) => (
                    <article
                      className="modulo-card"
                      key={modulo.titulo}
                    >
                      <span className="modulo-icono">
                        {modulo.icono}
                      </span>

                      <h3>
                        {modulo.titulo}
                      </h3>

                      <p>
                        {modulo.descripcion}
                      </p>

                      {modulo.area ? (
                        <button
                          className="boton-abrir-modulo"
                          onClick={() =>
                            setVista(modulo.area)
                          }
                        >
                          {modulo.boton}
                        </button>
                      ) : (
                        <span className="estado-modulo">
                          En preparación
                        </span>
                      )}
                    </article>
                  ))}
                </div>
              </section>

            </>
          ) : (
            // DASHBOARD DEL DOCENTE
            <section className="seccion">
              <h2>
                Panel del docente
              </h2>

              <p className="seccion-descripcion">
                Tu acceso de docente fue verificado
                correctamente.
              </p>

              <div className="modulos-grid">
                <article className="modulo-card">
                  <span className="modulo-icono">
                    👥
                  </span>

                  <h3>
                    Mis estudiantes
                  </h3>

                  <p>
                    Consulta los estudiantes asignados.
                  </p>

                  <span className="estado-modulo">
                    En preparación
                  </span>
                </article>

                <article className="modulo-card">
                  <span className="modulo-icono">
                    📈
                  </span>

                  <h3>
                    Seguimiento académico
                  </h3>

                  <p>
                    Revisa historiales y resultados.
                  </p>

                  <span className="estado-modulo">
                    En preparación
                  </span>
                </article>
              </div>
            </section>
          )}
        </main>
      </div>
    </div>
  );
}

export default App;
