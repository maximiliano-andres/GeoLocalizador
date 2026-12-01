import { useCallback, useEffect, useMemo, useState } from 'react';

function calcularDistanciaKm(lat1, lon1, lat2, lon2) {
  const R = 6371;
  const toRad = (deg) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return Math.round(R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
}

export default function InspectorIpModal({
  abierto,
  ipInicial,
  equipoContexto,
  apiBase,
  adminKey,
  onCerrar,
  onAuthRequired,
  onCopiar
}) {
  const [ipInput, setIpInput] = useState('');
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState(null);
  const [info, setInfo] = useState(null);

  const consultar = useCallback(
    async (ipAConsultar) => {
      const limpia = (ipAConsultar || '').trim();
      if (!limpia) return;
      setCargando(true);
      setError(null);
      try {
        const res = await fetch(`${apiBase}/api/ip?ip=${encodeURIComponent(limpia)}`, {
          headers: adminKey ? { 'X-Admin-Key': adminKey } : {}
        });
        if (res.status === 401) {
          onAuthRequired();
          return;
        }
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
          throw new Error(data.error || 'No se pudo consultar la IP.');
        }
        setInfo(data);
      } catch (err) {
        setInfo(null);
        setError(err.message);
      } finally {
        setCargando(false);
      }
    },
    [apiBase, adminKey, onAuthRequired]
  );

  useEffect(() => {
    if (!abierto) return;
    if (ipInicial) {
      setIpInput(ipInicial);
      consultar(ipInicial);
    } else {
      setIpInput('');
      setInfo(null);
      setError(null);
    }
  }, [abierto, ipInicial, consultar]);

  const cruceGps = useMemo(() => {
    if (
      !info ||
      info.esPrivada ||
      info.latitud == null ||
      info.longitud == null ||
      !equipoContexto ||
      equipoContexto.latitud == null ||
      equipoContexto.longitud == null
    ) {
      return null;
    }
    const km = calcularDistanciaKm(
      equipoContexto.latitud,
      equipoContexto.longitud,
      info.latitud,
      info.longitud
    );
    if (km <= 80) {
      return {
        clase: 'ok',
        titulo: `Coherente con el GPS de "${equipoContexto.etiqueta}"`,
        detalle: `Diferencia aproximada de ${km} km entre la central de red y el GPS (normal en proveedores ISP/móviles).`
      };
    }
    if (km <= 400) {
      return {
        clase: 'info',
        titulo: `Red en otra ciudad/región (~${km} km del GPS)`,
        detalle: `Común cuando el dispositivo usa datos móviles 4G/5G cuyo enrutamiento sale por otra ciudad.`
      };
    }
    return {
      clase: 'alerta',
      titulo: `⚠ Gran diferencia entre GPS e IP (~${km} km)`,
      detalle: `La IP reporta ${info.ciudad || info.pais || 'otra zona'}, muy lejos del GPS de "${equipoContexto.etiqueta}". Posible uso de VPN, proxy o conexión remota.`
    };
  }, [info, equipoContexto]);

  if (!abierto) return null;

  function copiarResumen() {
    if (!info) return;
    const lineas = [
      `IP: ${info.ip} (${info.version})`,
      ...(equipoContexto?.fechaCaptura
        ? [`Fecha/Hora UTC exacta: ${equipoContexto.fechaCaptura}`]
        : []),
      info.esPrivada
        ? 'Tipo: Red local / privada'
        : `Ubicación de red: ${[info.ciudad, info.region, info.pais].filter(Boolean).join(', ') || '—'}`,
      `ISP: ${info.isp || '—'}`,
      `Organización: ${info.organizacion || '—'} (${info.asn || 'Sin ASN'})`,
      `Hostname (PTR): ${info.hostnamePtr || '—'}`,
      `Bloque CIDR (RDAP): ${info.bloqueCidr || '—'}`,
      `Titular RDAP: ${info.titularRdap || '—'}`,
      `Registro regional: ${info.registroRegional || '—'}`,
      `Contacto abuso: ${info.contactoAbuso || '—'}`,
      `Tipo de red: ${info.tipoRed || '—'}`,
      `Seguridad: ${info.nivelSeguridad}`
    ];
    onCopiar(lineas.join('\n'), 'Resumen de IP copiado');
  }

  return (
    <div
      className="modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label="Inspector de IP"
      onClick={(e) => {
        if (e.target === e.currentTarget) onCerrar();
      }}
    >
      <div className="modal-card modal-lg">
        <div className="modal-head">
          <div>
            <h2>🔍 Inspector de IP</h2>
            <p className="modal-desc">
              Consulta segura desde el servidor: proveedor (ISP), organización (ASN), ubicación de red y señales de VPN/datacenter.
            </p>
          </div>
          <button type="button" className="btn-dismiss" onClick={onCerrar} aria-label="Cerrar">
            ✕
          </button>
        </div>

        <form
          className="ip-search-form"
          onSubmit={(e) => {
            e.preventDefault();
            consultar(ipInput);
          }}
        >
          <input
            type="text"
            placeholder="Ingresa una IPv4 o IPv6 (ej. 190.114.41.57)"
            value={ipInput}
            onChange={(e) => setIpInput(e.target.value)}
            required
          />
          <button type="submit" className="btn-primary" disabled={cargando}>
            {cargando ? 'Analizando...' : 'Analizar IP'}
          </button>
        </form>

        {error && <div className="sidebar-alert" role="alert">{error}</div>}

        {info && (
          <div className="ip-result">
            {/* Banner semáforo de seguridad */}
            <div className={`ip-banner ip-banner-${(info.nivelSeguridad || 'NORMAL').toLowerCase()}`}>
              <div className="ip-banner-top">
                <strong>
                  {info.bandera ? `${info.bandera} ` : ''}
                  {info.ip}
                </strong>
                <div className="ip-banner-badges">
                  <span className="badge badge-mail">{info.version}</span>
                  <span
                    className={`badge ${
                      info.nivelSeguridad === 'ALERTA'
                        ? 'badge-expirado'
                        : info.nivelSeguridad === 'PRIVADA'
                          ? 'badge-pendiente'
                          : 'badge-completado'
                    }`}
                  >
                    {info.tipoRed}
                  </span>
                </div>
              </div>
              <p>{info.resumenSeguridad}</p>
            </div>

            {/* Cruce automático GPS vs IP */}
            {cruceGps && (
              <div className={`ip-cross ip-cross-${cruceGps.clase}`}>
                <strong>{cruceGps.titulo}</strong>
                <span>{cruceGps.detalle}</span>
              </div>
            )}

            {!info.esPrivada && (
              <>
                <div className="ip-key-legend">
                  <span className="ip-key-tag">★ Dato clave</span>
                  <span>
                    Campos resaltados en dorado: esenciales para identificar el operador y la asignación exacta (IP + UTC + ISP/ASN/RDAP).
                  </span>
                </div>

                {equipoContexto?.fechaCaptura && (
                  <div className="ip-utc-strip">
                    <span className="ip-key-tag">★ Fecha / Hora UTC exacta</span>
                    <strong className="coords-val">{equipoContexto.fechaCaptura}</strong>
                  </div>
                )}

                <div className="ip-grid">
                  <section className="ip-card">
                    <h3>📍 Ubicación de red (aprox.)</h3>
                    <dl className="ip-dl">
                      <div className="ip-key-row">
                        <dt>★ Dirección IP</dt>
                        <dd className="coords-val">{info.ip}</dd>
                      </div>
                      <div>
                        <dt>País</dt>
                        <dd>{info.pais ? `${info.bandera || ''} ${info.pais} (${info.codigoPais || ''})` : '—'}</dd>
                      </div>
                      <div>
                        <dt>Región</dt>
                        <dd>{info.region || '—'}</dd>
                      </div>
                      <div>
                        <dt>Ciudad</dt>
                        <dd>{info.ciudad || '—'}</dd>
                      </div>
                      <div>
                        <dt>Código postal</dt>
                        <dd>{info.codigoPostal || '—'}</dd>
                      </div>
                      <div>
                        <dt>Zona horaria</dt>
                        <dd>{info.zonaHoraria ? `${info.zonaHoraria}${info.utcOffset ? ` (${info.utcOffset})` : ''}` : '—'}</dd>
                      </div>
                      <div>
                        <dt>Coords de red</dt>
                        <dd className="coords-val">
                          {info.latitud != null && info.longitud != null
                            ? `${info.latitud.toFixed(4)}, ${info.longitud.toFixed(4)}`
                            : '—'}
                        </dd>
                      </div>
                    </dl>
                  </section>

                  <section className="ip-card">
                    <h3>🌐 Proveedor y Red</h3>
                    <dl className="ip-dl">
                      <div className="ip-key-row">
                        <dt>★ Proveedor (ISP)</dt>
                        <dd>{info.isp || '—'}</dd>
                      </div>
                      <div>
                        <dt>Organización</dt>
                        <dd>{info.organizacion || '—'}</dd>
                      </div>
                      <div className="ip-key-row">
                        <dt>★ ASN</dt>
                        <dd className="coords-val">{info.asn || '—'}</dd>
                      </div>
                      <div>
                        <dt>Dominio</dt>
                        <dd>{info.dominio || '—'}</dd>
                      </div>
                      <div>
                        <dt>Clasificación</dt>
                        <dd>{info.tipoRed || '—'}</dd>
                      </div>
                      <div>
                        <dt>Señal VPN / Nube</dt>
                        <dd>{info.posibleVpnODatacenter ? 'Sí (revisar)' : 'No detectada'}</dd>
                      </div>
                    </dl>
                  </section>
                </div>

                <section className="ip-card">
                  <h3>🏛 Registro Oficial (RDAP) y DNS Inverso (PTR)</h3>
                  <dl className="ip-dl">
                    <div>
                      <dt>Hostname (PTR)</dt>
                      <dd className="coords-val">{info.hostnamePtr || 'Sin registro PTR'}</dd>
                    </div>
                    <div className="ip-key-row">
                      <dt>★ Bloque CIDR</dt>
                      <dd className="coords-val">{info.bloqueCidr || '—'}</dd>
                    </div>
                    <div className="ip-key-row">
                      <dt>★ Titular legal (RDAP)</dt>
                      <dd>{info.titularRdap || '—'}</dd>
                    </div>
                    <div>
                      <dt>Nombre de red</dt>
                      <dd>{info.nombreRedRdap || '—'}</dd>
                    </div>
                    <div>
                      <dt>Registro regional</dt>
                      <dd>{info.registroRegional || '—'}</dd>
                    </div>
                    <div className="ip-key-row">
                      <dt>★ Contacto abuso</dt>
                      <dd>{info.contactoAbuso || '—'}</dd>
                    </div>
                    <div>
                      <dt>Fuente GeoIP</dt>
                      <dd>{info.fuenteGeoIp || '—'}</dd>
                    </div>
                  </dl>
                </section>
              </>
            )}

            <div className="device-actions">
              <button type="button" className="btn-action btn-action-primary" onClick={copiarResumen}>
                Copiar resumen
              </button>
              {info.latitud != null && info.longitud != null && (
                <a
                  href={`https://www.openstreetmap.org/?mlat=${info.latitud}&mlon=${info.longitud}#map=12/${info.latitud}/${info.longitud}`}
                  target="_blank"
                  rel="noreferrer"
                  className="btn-action"
                >
                  Ver zona IP en mapa ↗
                </a>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
