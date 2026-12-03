import { useEffect, useState } from 'react';
import { cargarImagenEvaluacion } from './EscolarApi';

export default function ImagenEvaluacion({ autorizacion, id, alt = 'Imagen de la evaluación' }) {
  const [url, setUrl] = useState('');
  useEffect(() => {
    if (!id) { setUrl(''); return; }
    const ac = new AbortController();
    let objeto = '';
    cargarImagenEvaluacion(autorizacion, id, ac.signal).then(u => { objeto = u; if (!ac.signal.aborted) setUrl(u); })
      .catch(() => { if (!ac.signal.aborted) setUrl(''); });
    return () => { ac.abort(); if (objeto) URL.revokeObjectURL(objeto); };
  }, [autorizacion, id]);
  return url ? <img className="esc-form-image" src={url} alt={alt} /> : null;
}
