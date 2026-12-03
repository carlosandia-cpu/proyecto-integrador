const formas = {
 DOCENTE: <><rect x="9" y="3" width="13" height="12" rx="1"/><circle cx="5" cy="8" r="2"/><path d="M2 21v-6a3 3 0 0 1 6 0v6m2-8 4-4"/></>,
 ESTUDIANTE: <><path d="m2 9 10-5 10 5-10 5-10-5Zm4 2v6c4 3 8 3 12 0v-6m4-2v7"/></>,
 INICIO: <><path d="m3 10 9-7 9 7v10H3z"/><path d="M9 20v-7h6v7"/></>,
 MAT: <><rect x="5" y="3" width="14" height="18" rx="2"/><path d="M8 7h8M8 12h2m4 0h2M8 16h2m4 0h2"/></>,
 LECT: <><path d="M12 5v16M12 5C8 2 4 3 2 4v15c4-1 7 0 10 2 3-2 6-3 10-2V4c-4-1-7-1-10 1Z"/></>,
 CONCURSOS: <><path d="M7 3h10v7a5 5 0 0 1-10 0ZM7 5H3v3a4 4 0 0 0 4 4m10-7h4v3a4 4 0 0 1-4 4M12 15v6m-4 0h8"/></>,
 KAIROS: <><path d="m12 2 3 7 7 3-7 3-3 7-3-7-7-3 7-3Z"/></>,
 EVALUACIONES: <><rect x="5" y="4" width="14" height="17" rx="2"/><path d="M9 4V2h6v2M8 11l2 2 5-5M8 17h8"/></>,
 ESCUELA: <><path d="m2 9 10-6 10 6M4 10v11h16V10M9 21v-6h6v6M7 10h1m8 0h1"/></>,
 PERFIL: <><path d="M3 3v18h18M7 17v-5m5 5V7m5 10V4"/></>
};
export default function Icono({nombre}) {return <svg className="ui-icono" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{formas[nombre] || formas.INICIO}</svg>}
