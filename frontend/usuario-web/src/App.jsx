import { apiFetch } from './sesion';
import { useEffect, useState } from "react";
import Actividades from "./Actividades";
import Concursos from "./Concursos";
import Kairos from "./Kairos";
import PerfilAcademico from "./PerfilAcademico";
import MiEscuela from "./MiEscuela";
import Evaluaciones from "./Evaluaciones";
import PanelDocente from "./PanelDocente";
import PanelAdmin from "./PanelAdmin";
import "./App.css";
import Icono from "./Icono";
import Layout from "./components/Layout";
import RegistroEstudiante from "./RegistroEstudiante";
import Tema from "./Tema";

const API = "";

const modulos = [
  {
    icono: "MAT",
    titulo: "Matemáticas",
    descripcion: "Practica ejercicios y fortalece tus habilidades.",
    area: "MAT",
    boton: "Abrir actividades",
  },
  {
    icono: "LECT",
    titulo: "Comprensión lectora",
    descripcion: "Mejora tu lectura y comprensión de textos.",
    area: "LECT",
    boton: "Abrir actividades",
  },
  {
    icono: "CONCURSOS",
    titulo: "Concursos",
    descripcion:
      "Participa en competencias académicas con otros estudiantes.",
    area: "CONCURSOS",
    boton: "Ver concursos",
  },
  {
    icono: "KAIROS",
    titulo: "Kairos IA",
    descripcion: "Consulta tus dudas con tu tutor educativo inteligente.",
    area: "KAIROS",
    boton: "Hablar con Kairos",
  },
  {
    icono: "EVALUACIONES",
    titulo: "Evaluaciones docentes",
    descripcion: "Resuelve las pruebas oficiales de tus docentes.",
    area: "EVALUACIONES",
    boton: "Ver evaluaciones",
  },
  {
    icono: "ESCUELA",
    titulo: "Mi escuela",
    descripcion: "Consulta tu colegio y solicita ingreso a una sección.",
    area: "ESCUELA",
    boton: "Ver mi sección",
  },
  {
    icono: "PERFIL",
    titulo: "Mis resultados",
    descripcion: "Consulta tu rendimiento académico.",
    area: "PERFIL",
    boton: "Ver mi perfil",
  },
];

const destinosEstudiante = [
  { id: null, etiqueta: "Inicio", icono: "INICIO" },
  { id: "MAT", etiqueta: "Matemáticas", icono: "MAT", grupo: "Aprendizaje" },
  { id: "LECT", etiqueta: "Comprensión lectora", icono: "LECT", grupo: "Aprendizaje" },
  { id: "CONCURSOS", etiqueta: "Concursos", icono: "CONCURSOS", grupo: "Aprendizaje" },
  { id: "PERFIL", etiqueta: "Mi perfil académico", icono: "PERFIL", grupo: "Mi espacio" },
  { id: "ESCUELA", etiqueta: "Mi escuela", icono: "ESCUELA", grupo: "Mi espacio" },
  { id: "EVALUACIONES", etiqueta: "Evaluaciones docentes", icono: "EVALUACIONES", grupo: "Mi espacio" },
  { id: "KAIROS", etiqueta: "KAIROS IA", icono: "KAIROS", grupo: "Mi espacio" },
];

function App() {
  const [registro, setRegistro] = useState(false);
  const [avisoRegistro, setAvisoRegistro] = useState("");
  const [mostrarClave, setMostrarClave] = useState(false);
  const [busquedaModulos, setBusquedaModulos] = useState("");
  const [restaurando, setRestaurando] = useState(true);
  const [correo, setCorreo] = useState("");
  const [clave, setClave] = useState("");

  const [usuario, setUsuario] = useState(null);
  const [autorizacion, setAutorizacion] = useState("");
  const [vista, setVista] = useState(null);
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let vigente = true;
    apiFetch('/sesion').then(r => r.ok ? r.json() : null).then(datos => {
      if (vigente && datos?.rol) { setUsuario(datos); setAutorizacion("sesion"); }
    }).catch(() => {}).finally(() => { if (vigente) setRestaurando(false); });
    return () => { vigente = false; };
  }, []);
  // Iniciar sesión con la autenticación de Spring Boot.
  async function iniciarSesion(evento) {
    evento.preventDefault();

    setCargando(true);
    setError("");
    setAvisoRegistro("");

    try {
      await apiFetch('/sesion');
      const respuesta = await apiFetch('/sesion/ingresar', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ correo: correo.trim(), clave }),
      });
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
        rol !== "DOCENTE" &&
        rol !== "ADMIN"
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
      setAutorizacion("sesion");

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
  async function cerrarSesion() {
    if (!window.dispatchEvent(new CustomEvent("smartia:antes-de-navegar", { cancelable: true, detail: { destino: null } }))) return;
    try {
      const r = await apiFetch('/sesion/salir', {method:'POST'});
      if (!r.ok) throw new Error();
    } catch { window.alert('No se pudo cerrar la sesión. Reintenta.'); return; }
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
    // Los formularios cronometrados pueden advertir antes de abandonar su pantalla.
    if (!window.dispatchEvent(new CustomEvent("smartia:antes-de-navegar", { cancelable: true, detail: { destino } }))) return;
    // Los temporizadores de concursos son controlados por el servidor.
    // Salir de una pregunta no congela ni reinicia su tiempo.
    setVista(destino);
    window.scrollTo(0, 0);
  }

  if (restaurando) return <div className="sesion-cargando" role="status"><span className="marca-monograma">S</span><p>Preparando tu espacio…</p></div>;

  // Docente y administrador tienen paneles separados por rol.
  if (usuario?.rol === "DOCENTE") {
    return <PanelDocente usuario={usuario} autorizacion={autorizacion} cerrarSesion={cerrarSesion} />;
  }
  if (usuario?.rol === "ADMIN") {
    return <PanelAdmin usuario={usuario} autorizacion={autorizacion} cerrarSesion={cerrarSesion} />;
  }

  // Pantalla de inicio de sesión.
  if (!usuario) {
    return (
      <div className="login-page">
        <div className="smartia-tema-login"><Tema /></div>
        <div className="login-panel">
          <div className="marca">
            <span className="marca-icono">
              <span className="marca-monograma">S</span>
            </span>

            <p className="marca-edicion">SMARTIA / ESPACIO DE APRENDIZAJE</p>
            <h1>Tu siguiente<br/>gran idea<br/><em>empieza aquí.</em></h1>

            <p>
              Un espacio para practicar, descubrir y avanzar a tu ritmo.
            </p>
            <div className="marca-rutas"><span>01 / Matemáticas</span><span>02 / Lectura</span><span>03 / Kairos IA</span></div>
            <div className="orbita" aria-hidden="true"><i/><i/><i/><span>Aprende.<br/>Conecta.<br/>Avanza.</span></div>
          </div>

          {registro ? <RegistroEstudiante volver={()=>{setRegistro(false);setError("");}} creado={email=>{setCorreo(email);setClave("");setMostrarClave(false);setError("");setAvisoRegistro("Cuenta creada. Inicia sesión para comenzar.");setRegistro(false);}}/> : <form
            className="login-card"
            onSubmit={iniciarSesion}
          >
            <span className="login-etiqueta">TU ESPACIO, TUS POSIBILIDADES</span><h2>Bienvenido a SmartIA</h2>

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
              type={mostrarClave ? "text" : "password"}
              placeholder="Ingresa tu contraseña"
              autoComplete="current-password"
              value={clave}
              onChange={(e) =>
                setClave(e.target.value)
              }
              required
            />

            <button className="ver-clave" type="button" aria-pressed={mostrarClave} onClick={() => setMostrarClave(v => !v)}>{mostrarClave ? "Ocultar contraseña" : "Mostrar contraseña"}</button>

            {avisoRegistro && <p className="registro-ok" role="status">{avisoRegistro}</p>}
            {error && (
              <div className="mensaje-error" role="alert">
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
              ¿Aún no tienes cuenta? <button type="button" className="registro-enlace" disabled={cargando} onClick={()=>{setRegistro(true);setError("");setAvisoRegistro("");setClave("");}}>Crear cuenta de estudiante</button>
              <span className="registro-docente">Las cuentas de docentes se gestionan desde administración.</span>
            </p>
          </form>}
        </div>
      </div>
    );
  }

  // El mismo Layout permanece montado al cambiar de módulo.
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
    } else if (vista === "EVALUACIONES") {
      contenido = <Evaluaciones autorizacion={autorizacion} volver={() => navegarA(null)} />;
    } else if (vista === "ESCUELA") {
      contenido = <MiEscuela autorizacion={autorizacion} volver={() => navegarA(null)} />;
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

    if (!contenido) {
      contenido = (
        <main className="panel-contenido">
          {/* BIENVENIDA */}
          <section className="bienvenida">
            <div>
              <span>
                UN NUEVO DÍA PARA APRENDER
              </span>

              <h1>
                ¡Hola, {usuario.nombre}!
              </h1>

              <p>
                Continúa aprendiendo y descubre nuevos desafíos.
              </p>
            </div>

            <button className="hero-accion" onClick={() => navegarA("MAT")}>Continuar con matemáticas <span aria-hidden="true">→</span></button>
            <div className="bienvenida-icono">
              <svg className="hero-geometria" aria-hidden="true" viewBox="0 0 120 120" width="150" height="150"><g fill="none" stroke="currentColor" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"><path d="M60 34c-15-10-29-10-43-4v52c15-6 30-5 43 5 13-10 28-11 43-5V30c-14-6-28-6-43 4Zm0 0v53M27 44c8-3 17-2 25 2m-25 9c8-3 17-2 25 2m16-11c8-4 17-5 25-2m-25 13c8-4 17-5 25-2M60 8v9m-17-5 5 7m29-7-5 7"/></g></svg>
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
              <button type="button" className="perfil-abrir" onClick={() => navegarA("PERFIL")}>Ver perfil académico →</button>
            </div>
          </section>

          {/* DASHBOARD DEL ESTUDIANTE */}
          <>
              <section className="seccion">
                <h2>
                  Elige tu próximo paso
                </h2>

                <p className="seccion-descripcion">
                  Elige una actividad, consulta tus resultados o estudia con Kairos.
                </p>

                <label className="buscar-modulos">Buscar en tu espacio<input type="search" placeholder="Lectura, concursos, resultados…" value={busquedaModulos} onChange={e => setBusquedaModulos(e.target.value)}/></label>
                {busquedaModulos && !modulos.some(m => (m.titulo+' '+m.descripcion).toLocaleLowerCase().includes(busquedaModulos.toLocaleLowerCase())) && <p role="status">No hay módulos con ese nombre. Prueba otra búsqueda.</p>}
                <div className="modulos-grid">
                  {modulos.filter(m => (m.titulo+' '+m.descripcion).toLocaleLowerCase().includes(busquedaModulos.toLocaleLowerCase())).map((modulo) => (
                    <article
                      className="modulo-card"
                      key={modulo.titulo}
                    >
                      <span className="modulo-icono">
                        <Icono nombre={modulo.icono} />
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
                            navegarA(modulo.area)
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
        </main>
      );
    }
    return (
      <Layout usuario={usuario} destinos={destinosEstudiante} actual={vista}
        navegar={navegarA} cerrarSesion={cerrarSesion}>
        <div key={vista || "INICIO"} className="smartia-vista" data-vista={vista || "INICIO"}>
          {contenido}
        </div>
      </Layout>
    );
}

export default App;
