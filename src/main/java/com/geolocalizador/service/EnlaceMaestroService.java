package com.geolocalizador.service;

import com.geolocalizador.dto.CrearEnlaceMaestroRequest;
import com.geolocalizador.dto.EnlaceMaestroResponse;
import com.geolocalizador.dto.EnlaceResponse;
import com.geolocalizador.dto.RegistrarDesdeMaestroRequest;
import com.geolocalizador.model.EnlaceMaestro;
import com.geolocalizador.model.EnlaceUbicacion;
import com.geolocalizador.model.Ubicacion;
import com.geolocalizador.repository.EnlaceMaestroRepository;
import com.geolocalizador.repository.EnlaceUbicacionRepository;
import com.geolocalizador.repository.UbicacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class EnlaceMaestroService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int MAX_INTENTOS_PIN = 5;
    private static final long VENTANA_BLOQUEO_SEGUNDOS = 300; // 5 minutos

    private final EnlaceMaestroRepository maestroRepository;
    private final EnlaceUbicacionRepository enlaceRepository;
    private final UbicacionRepository ubicacionRepository;
    private final GeocodificacionInversaService geocodificacionInversaService;
    private final ConcurrentHashMap<String, Deque<Instant>> intentosFallidos = new ConcurrentHashMap<>();

    public EnlaceMaestroService(EnlaceMaestroRepository maestroRepository,
                                EnlaceUbicacionRepository enlaceRepository,
                                UbicacionRepository ubicacionRepository,
                                GeocodificacionInversaService geocodificacionInversaService) {
        this.maestroRepository = maestroRepository;
        this.enlaceRepository = enlaceRepository;
        this.ubicacionRepository = ubicacionRepository;
        this.geocodificacionInversaService = geocodificacionInversaService;
    }

    @Transactional
    public EnlaceMaestroResponse crearMaestro(CrearEnlaceMaestroRequest request, String baseUrl) {
        String token = generarTokenSeguro(24);
        String salt = generarTokenSeguro(16);
        String pinHash = hashPin(salt, request.pin().trim());

        Instant expiracion = Instant.now().plus(request.horasExpiracionEfectivas(), ChronoUnit.HOURS);
        EnlaceMaestro maestro = new EnlaceMaestro(
                token,
                request.nombre().trim(),
                request.pais().trim(),
                request.zona().trim(),
                salt,
                pinHash,
                request.maxUsosEfectivos(),
                expiracion
        );
        EnlaceMaestro guardado = maestroRepository.save(maestro);
        return EnlaceMaestroResponse.fromEntity(guardado, baseUrl);
    }

    @Transactional(readOnly = true)
    public List<EnlaceMaestroResponse> listarMaestros(String baseUrl) {
        return maestroRepository.findAllByOrderByFechaCreacionDesc()
                .stream()
                .map(m -> EnlaceMaestroResponse.fromEntity(m, baseUrl))
                .toList();
    }

    @Transactional(readOnly = true)
    public EnlaceMaestroResponse obtenerPorToken(String token, String baseUrl) {
        return EnlaceMaestroResponse.fromEntity(buscarPorToken(token), baseUrl);
    }

    @Transactional
    public EnlaceResponse registrarDispositivo(String token,
                                               RegistrarDesdeMaestroRequest request,
                                               String baseUrl,
                                               String ipOrigen) {
        String rateKey = token + "|" + (ipOrigen != null ? ipOrigen : "unknown");
        verificarNoBloqueado(rateKey);

        EnlaceMaestro maestro = buscarPorToken(token);
        if (!maestro.isActivo()) {
            throw new IllegalStateException("Este enlace maestro fue revocado.");
        }
        if (maestro.estaExpirado()) {
            throw new IllegalStateException("Este enlace maestro ya expiró.");
        }
        if (maestro.alcanzoLimite()) {
            throw new IllegalStateException("Este enlace maestro alcanzó su límite máximo de registros.");
        }

        String hashRecibido = hashPin(maestro.getPinSalt(), request.pin().trim());
        boolean pinValido = MessageDigest.isEqual(
                maestro.getPinHash().getBytes(StandardCharsets.UTF_8),
                hashRecibido.getBytes(StandardCharsets.UTF_8)
        );
        if (!pinValido) {
            registrarFalloPin(rateKey);
            throw new SecurityException("PIN de seguridad incorrecto.");
        }
        intentosFallidos.remove(rateKey);

        String tipo = limpiar(request.tipoDispositivo());
        String so = limpiar(request.sistemaOperativo());
        String navegador = limpiar(request.navegador());
        String etiqueta = construirEtiquetaAutomatica(request.etiquetaOpcional(), tipo, so, maestro.getZona());

        String direccion = geocodificacionInversaService.obtenerDireccionAproximada(
                request.latitud(),
                request.longitud()
        );

        String enlaceToken = UUID.randomUUID().toString();
        Instant ahora = Instant.now();
        EnlaceUbicacion registro = new EnlaceUbicacion(enlaceToken, etiqueta, maestro.getFechaExpiracion());
        registro.setLatitud(request.latitud());
        registro.setLongitud(request.longitud());
        registro.setPrecisionMetros(request.precisionMetros());
        registro.setDireccionAproximada(direccion);
        registro.setTipoDispositivo(tipo);
        registro.setSistemaOperativo(so);
        registro.setNavegador(navegador);
        registro.setResolucionPantalla(limpiar(request.resolucionPantalla()));
        registro.setZonaHoraria(limpiar(request.zonaHoraria()));
        registro.setIdioma(limpiar(request.idioma()));
        registro.setIpOrigen(limpiar(ipOrigen));
        registro.setPais(maestro.getPais());
        registro.setZona(maestro.getZona());
        registro.setMaestroToken(maestro.getToken());
        registro.setFechaCaptura(ahora);
        registro.setEstado(EnlaceUbicacion.Estado.COMPLETADO);

        EnlaceUbicacion guardado = enlaceRepository.save(registro);
        maestro.incrementarUsos();
        maestroRepository.save(maestro);

        String descripcion = String.format("Link maestro (%s · %s)%s",
                maestro.getPais(),
                maestro.getZona(),
                request.precisionMetros() != null
                        ? String.format(" — precisión aprox. %.0f m", request.precisionMetros())
                        : "");
        ubicacionRepository.save(new Ubicacion(
                etiqueta,
                descripcion,
                request.latitud(),
                request.longitud(),
                direccion
        ));

        return EnlaceResponse.fromEntity(guardado, baseUrl);
    }

    @Transactional
    public EnlaceMaestroResponse revocarMaestro(String token, String baseUrl) {
        EnlaceMaestro maestro = buscarPorToken(token);
        maestro.setActivo(false);
        EnlaceMaestro actualizado = maestroRepository.save(maestro);
        return EnlaceMaestroResponse.fromEntity(actualizado, baseUrl);
    }

    @Transactional
    public void eliminarMaestro(String token) {
        EnlaceMaestro maestro = buscarPorToken(token);
        maestroRepository.delete(maestro);
    }

    private EnlaceMaestro buscarPorToken(String token) {
        return maestroRepository.findByToken(token)
                .orElseThrow(() -> new NoSuchElementException("Enlace maestro no encontrado."));
    }

    private void verificarNoBloqueado(String key) {
        Deque<Instant> cola = intentosFallidos.get(key);
        if (cola == null) return;
        Instant limite = Instant.now().minusSeconds(VENTANA_BLOQUEO_SEGUNDOS);
        synchronized (cola) {
            while (!cola.isEmpty() && cola.peekFirst().isBefore(limite)) {
                cola.pollFirst();
            }
            if (cola.size() >= MAX_INTENTOS_PIN) {
                throw new SecurityException("Demasiados intentos fallidos de PIN. Espera 5 minutos e intenta nuevamente.");
            }
        }
    }

    private void registrarFalloPin(String key) {
        Deque<Instant> cola = intentosFallidos.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (cola) {
            cola.addLast(Instant.now());
        }
    }

    private static String construirEtiquetaAutomatica(String opcional, String tipo, String so, String zona) {
        String custom = limpiar(opcional);
        if (custom != null) {
            return custom;
        }
        String base = (tipo != null ? tipo : "Dispositivo") + (so != null ? " " + so : "");
        return base + " · " + zona;
    }

    private static String generarTokenSeguro(int bytes) {
        byte[] buffer = new byte[bytes];
        SECURE_RANDOM.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    private static String hashPin(String salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + pin).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String limpiar(String valor) {
        if (valor == null) return null;
        String trimmed = valor.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
