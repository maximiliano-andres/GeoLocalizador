import { useState } from 'react';

const PAISES_RAPIDOS = [
  'Chile',
  'México',
  'Colombia',
  'Perú',
  'Argentina',
  'España',
  'Estados Unidos'
];

const DURACIONES_HORAS = [
  { label: '8 h', valor: 8 },
  { label: '24 h', valor: 24 },
  { label: '3 días', valor: 72 },
  { label: '7 días', valor: 168 },
  { label: '30 días', valor: 720 }
];

function generarPinAleatorio() {
  const arr = new Uint32Array(1);
  crypto.getRandomValues(arr);
  return String(100000 + (arr[0] % 900000));
}

function formatearFecha(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('es-CL', {
    dateStyle: 'short',
    timeStyle: 'short'
  });
}

export default function MaestrosModal({
  abierto,
  onCerrar,
  maestros,
  apiBase,
  adminKey,
  onAuthRequired,
  onRecargarMaestros,
  onCopiar,
  onToast
}) {
  const [nombre, setNombre] = useState('');
  const [pais, setPais] = useState('Chile');
  const [zona, setZona] = useState('');
  const [pin, setPin] = useState(() => generarPinAleatorio());
  const [horasExpiracion, setHorasExpiracion] = useState(24);
  const [maxUsos, setMaxUsos] = useState(100);

  const [enviando, setEnviando] = useState(false);
  const [accionToken, setAccionToken] = useState(null);
  const [errorLocal, setErrorLocal] = useState(null);
  const [ultimoCreado, setUltimoCreado] = useState(null); // { ...data, pinPlano }

  if (!abierto) return null;

  const authHeaders = adminKey ? { 'X-Admin-Key': adminKey } : {};

  async function handleCrear(e) {
    e.preventDefault();
    setErrorLocal(null);
    setUltimoCreado(null);
    setEnviando(true);
    try {
      const pinLimpio = pin.trim();
      const res = await fetch(`${apiBase}/api/maestros`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', ...authHeaders },
        body: JSON.stringify({
          nombre: nombre.trim(),
          pais: pais.trim(),
          zona: zona.trim(),
          pin: pinLimpio,
          horasExpiracion: Number(horasExpiracion) || 24,
          maxUsos: Number(maxUsos) || 100
        })
      });
      if (res.status === 401) {
        onAuthRequired();
        return;
      }
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        const detalle = data.error || Object.values(data).join('. ') || 'No se pudo crear el link maestro.';
        throw new Error(detalle);
      }
      setUltimoCreado({ ...data, pinPlano: pinLimpio });
      setNombre('');
      setZona('');
      setPin(generarPinAleatorio());
      onToast(`Link maestro creado para ${data.pais} · ${data.zona}`);
      await onRecargarMaestros();
    } catch (err) {
      setErrorLocal(err.message);
    } finally {
      setEnviando(false);
    }
  }

  async function revocarMaestro(item) {
    setAccionToken(item.token);
    setErrorLocal(null);
    try {
      const res = await fetch(`${apiBase}/api/maestros/${encodeURIComponent(item.token)}/revocar`, {
        method: 'PATCH',
        headers: authHeaders
      });
      if (res.status === 401) {
        onAuthRequired();
        return;
      }
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.error || 'No se pudo revocar el link maestro.');
      }
      onToast(`Link maestro "${item.nombre}" revocado`);
      await onRecargarMaestros();
    } catch (err) {
      setErrorLocal(err.message);
    } finally {
      setAccionToken(null);
    }
  }

  async function eliminarMaestro(item) {
    if (!window.confirm(`¿Eliminar el link maestro "${item.nombre}" (${item.pais} · ${item.zona})?`)) {
      return;
    }
    setAccionToken(item.token);
    setErrorLocal(null);
    try {
      const res = await fetch(`${apiBase}/api/maestros/${encodeURIComponent(item.token)}`, {
        method: 'DELETE',
        headers: authHeaders
      });
      if (res.status === 401) {
        onAuthRequired();
        return;
      }
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.error || 'No se pudo eliminar el link maestro.');
      }
      onToast(`Link maestro "${item.nombre}" eliminado`);
      await onRecargarMaestros();
    } catch (err) {
      setErrorLocal(err.message);
    } finally {
      setAccionToken(null);
    }
  }

  const urlWhatsAppMaestro = (item, pinPlano) => {
    const textoPin = pinPlano ? `\nPIN de seguridad: ${pinPlano}` : '';
    return `https://wa.me/?text=${encodeURIComponent(
      `Hola, usa este enlace maestro (${item.pais} · ${item.zona}) desde tu móvil para registrar tu equipo con GPS de alta precisión:\n${item.urlMaestro}${textoPin}`
    )}`;
  };

  return (
    <div
      className="modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label="Links Maestros por País y Zona"
      onClick={(e) => {
        if (e.target === e.currentTarget) onCerrar();
      }}
    >
      <div className="modal-card modal-lg">
        <div className="modal-head">
          <div>
            <h2>🌐 Links Maestros para Móviles</h2>
            <p className="modal-desc">
              Un solo enlace seguro por <strong>País y Zona</strong> con PIN cifrado (SHA-256), auto-llenado de datos del dispositivo y calibración GPS de máxima precisión.
            </p>
          </div>
          <button type="button" className="btn-dismiss" onClick={onCerrar} aria-label="Cerrar">
            ✕
          </button>
        </div>

        <form onSubmit={handleCrear} className="form">
          <div className="form-grid-2">
            <div className="field">
              <label htmlFor="m-nombre">Nombre de campaña o flota *</label>
              <input
                id="m-nombre"
                type="text"
                placeholder="Ej. Flota Terreno Norte, Repartidores CDMX..."
                value={nombre}
                onChange={(e) => setNombre(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="m-zona">Zona / Ciudad / Sucursal *</label>
              <input
                id="m-zona"
                type="text"
                placeholder="Ej. Santiago Centro, CDMX Sur, Bogotá..."
                value={zona}
                onChange={(e) => setZona(e.target.value)}
                required
              />
            </div>
          </div>

          <div className="field">
            <label htmlFor="m-pais">País *</label>
            <input
              id="m-pais"
              type="text"
              placeholder="Ej. Chile, México, Colombia..."
              value={pais}
              onChange={(e) => setPais(e.target.value)}
              required
            />
            <div className="chip-row">
              {PAISES_RAPIDOS.map((p) => (
                <button
                  key={p}
                  type="button"
                  className={`chip ${pais === p ? 'chip-active' : ''}`}
                  onClick={() => setPais(p)}
                >
                  {p}
                </button>
              ))}
            </div>
          </div>

          <div className="form-grid-2">
            <div className="field">
              <label htmlFor="m-pin">PIN de seguridad (4–20 caracteres) *</label>
              <div className="pin-row">
                <input
                  id="m-pin"
                  type="text"
                  minLength={4}
                  maxLength={20}
                  value={pin}
                  onChange={(e) => setPin(e.target.value)}
                  required
                />
                <button
                  type="button"
                  className="btn-action"
                  onClick={() => setPin(generarPinAleatorio())}
                  title="Generar nuevo PIN aleatorio"
                >
                  🎲 Nuevo PIN
                </button>
              </div>
            </div>

            <div className="field">
              <label htmlFor="m-max">Límite de registros</label>
              <input
                id="m-max"
                type="number"
                min={1}
                max={5000}
                value={maxUsos}
                onChange={(e) => setMaxUsos(e.target.value)}
              />
            </div>
          </div>

          <div className="field">
            <label>Vigencia del Link Maestro</label>
            <div className="preset-row">
              {DURACIONES_HORAS.map((opt) => (
                <button
                  key={opt.valor}
                  type="button"
                  className={`preset-btn ${Number(horasExpiracion) === opt.valor ? 'preset-active' : ''}`}
                  onClick={() => setHorasExpiracion(opt.valor)}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>

          <button type="submit" className="btn-primary btn-full" disabled={enviando}>
            {enviando ? 'Generando Link Maestro...' : '🔒 Generar Link Maestro seguro'}
          </button>
        </form>

        {errorLocal && <div className="sidebar-alert" role="alert">{errorLocal}</div>}

        {ultimoCreado && (
          <div className="ready-box" role="status">
            <div className="ready-head">
              <strong>
                ✅ Link Maestro listo · 🌍 {ultimoCreado.pais} · {ultimoCreado.zona}
              </strong>
            </div>
            <div className="pin-banner">
              Guarda este PIN ahora (se almacena cifrado y no se vuelve a mostrar):{' '}
              <strong>{ultimoCreado.pinPlano}</strong>
            </div>
            <code className="mini-url">{ultimoCreado.urlMaestro}</code>
            <div className="device-actions">
              <button
                type="button"
                className="btn-action btn-action-primary"
                onClick={() =>
                  onCopiar(
                    `${ultimoCreado.urlMaestro}\nPIN: ${ultimoCreado.pinPlano}`,
                    'Enlace y PIN copiados'
                  )
                }
              >
                Copiar enlace + PIN
              </button>
              <a
                href={urlWhatsAppMaestro(ultimoCreado, ultimoCreado.pinPlano)}
                target="_blank"
                rel="noreferrer"
                className="btn-action btn-whatsapp"
              >
                Enviar por WhatsApp
              </a>
              <a
                href={ultimoCreado.urlMaestro}
                target="_blank"
                rel="noreferrer"
                className="btn-action"
              >
                Probar enlace
              </a>
            </div>
          </div>
        )}

        <div className="maestros-list-wrap">
          <h3>Links Maestros creados ({maestros.length})</h3>
          {maestros.length === 0 ? (
            <p className="modal-desc">Todavía no has generado ningún link maestro.</p>
          ) : (
            <div className="maestros-list">
              {maestros.map((m) => {
                const ocupado = accionToken === m.token;
                const estadoTexto = !m.activo
                  ? 'Revocado'
                  : m.disponible
                    ? 'Activo'
                    : 'Expirado / Lleno';
                const estadoClase = m.disponible ? 'completado' : 'expirado';

                return (
                  <article key={m.token} className="maestro-item">
                    <div className="maestro-item-top">
                      <div>
                        <strong>{m.nombre}</strong>
                        <div className="maestro-zone">
                          🌍 {m.pais} · {m.zona}
                        </div>
                      </div>
                      <div className="maestro-badges">
                        <span className={`badge badge-${estadoClase}`}>{estadoTexto}</span>
                        <span className="badge badge-mail">
                          {m.usosActuales} / {m.maxUsos} equipos
                        </span>
                      </div>
                    </div>

                    <div className="meta">
                      Vence: {formatearFecha(m.fechaExpiracion)}
                    </div>

                    <code className="mini-url">{m.urlMaestro}</code>

                    <div className="device-actions">
                      <button
                        type="button"
                        className="btn-action btn-action-primary"
                        onClick={() => onCopiar(m.urlMaestro, 'Link maestro copiado')}
                      >
                        Copiar link
                      </button>
                      <a
                        href={urlWhatsAppMaestro(m, null)}
                        target="_blank"
                        rel="noreferrer"
                        className="btn-action btn-whatsapp"
                      >
                        WhatsApp
                      </a>
                      {m.activo && (
                        <button
                          type="button"
                          className="btn-action btn-danger-ghost"
                          onClick={() => revocarMaestro(m)}
                          disabled={ocupado}
                        >
                          Revocar
                        </button>
                      )}
                      <button
                        type="button"
                        className="btn-action btn-danger-ghost"
                        onClick={() => eliminarMaestro(m)}
                        disabled={ocupado}
                      >
                        Eliminar
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
