package com.geolocalizador.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.geolocalizador.dto.IpInfoResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Service
public class IpInfoService {

    private static final Logger log = LoggerFactory.getLogger(IpInfoService.class);
    private static final Pattern IP_CHARS = Pattern.compile("^[0-9a-fA-F:.]+$");
    private static final long CACHE_TTL_SEGUNDOS = 900; // 15 minutos
    private static final int MAX_CACHE_SIZE = 500;

    private static final List<String> PALABRAS_DATACENTER_VPN = List.of(
            "amazon", "amazonaws", "aws", "google cloud", "google llc", "googleusercontent",
            "microsoft azure", "digitalocean", "hetzner", "ovh", "vultr", "linode", "akamai",
            "cloudflare", "oracle cloud", "nordvpn", "expressvpn", "proton", "mullvad",
            "surfshark", "private internet", "datacenter", "hosting", "vps", "proxy", "tor exit"
    );

    private static final List<String> PALABRAS_MOVIL = List.of(
            "mobile", "móvil", "movil", "cellular", "wireless", "entel pcs", "wom",
            "movistar", "claro", "telcel", "tigo", "personal", "vodafone", "t-mobile", "lte", "5g"
    );

    private final boolean enabled;
    private final String ipinfoToken;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public IpInfoService(@Value("${app.ip-lookup.enabled:true}") boolean enabled,
                         @Value("${app.ipinfo.token:}") String ipinfoToken,
                         ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.ipinfoToken = ipinfoToken == null ? "" : ipinfoToken.trim();
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public IpInfoResponse consultarIp(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) {
            throw new IllegalArgumentException("Debes indicar una dirección IP válida.");
        }
        String ip = rawIp.trim();
        if (ip.length() > 45 || !IP_CHARS.matcher(ip).matches()) {
            throw new IllegalArgumentException("Formato de IP inválido. Ingresa una IPv4 o IPv6 válida.");
        }

        InetAddress address;
        try {
            address = InetAddress.getByName(ip);
        } catch (Exception ex) {
            throw new IllegalArgumentException("No se pudo interpretar la dirección IP proporcionada.");
        }

        String version = (address instanceof Inet6Address) ? "IPv6" : "IPv4";
        if (esIpPrivadaOReservada(address)) {
            return new IpInfoResponse(
                    ip,
                    version,
                    true,
                    null, null, null, null, null, null,
                    null, null, null, null,
                    null, null, null, null,
                    "Red local / privada",
                    false,
                    "PRIVADA",
                    "Esta IP pertenece a una red local o reservada (localhost / LAN). Solo las IPs públicas de internet tienen ubicación y proveedor asignados.",
                    null, null, null, null, null, null, "local"
            );
        }

        CacheEntry cached = cache.get(ip);
        if (cached != null && Instant.now().isBefore(cached.expiraEn())) {
            return cached.valor();
        }

        if (!enabled) {
            throw new IllegalStateException("La consulta externa de IP está desactivada en este entorno.");
        }

        // Ejecutar GeoIP, RDAP oficial y DNS Inverso (PTR) en paralelo
        CompletableFuture<GeoDatos> geoFuture = CompletableFuture.supplyAsync(() -> consultarGeoIp(ip, version));
        CompletableFuture<RdapDatos> rdapFuture = CompletableFuture.supplyAsync(() -> consultarRdapOficial(ip))
                .completeOnTimeout(RdapDatos.VACIO, 4, TimeUnit.SECONDS)
                .exceptionally(ex -> RdapDatos.VACIO);
        CompletableFuture<String> ptrFuture = CompletableFuture.supplyAsync(() -> resolverPtr(address, ip))
                .completeOnTimeout(null, 2, TimeUnit.SECONDS)
                .exceptionally(ex -> null);

        GeoDatos geo = geoFuture.join();
        RdapDatos rdap = rdapFuture.join();
        String ptr = ptrFuture.join();

        String combinado = String.join(" ",
                noNulo(geo.isp),
                noNulo(geo.organizacion),
                noNulo(geo.dominio),
                noNulo(rdap.titular),
                noNulo(rdap.nombreRed),
                noNulo(ptr)
        ).toLowerCase(Locale.ROOT);

        boolean posibleVpnODc = geo.vpnDetectada || PALABRAS_DATACENTER_VPN.stream().anyMatch(combinado::contains);
        boolean posibleMovil = !posibleVpnODc && PALABRAS_MOVIL.stream().anyMatch(combinado::contains);

        String tipoRed = posibleVpnODc
                ? "Datacenter / Posible VPN"
                : posibleMovil
                    ? "Operador móvil / ISP"
                    : "ISP / Red fija";

        String nivelSeguridad = posibleVpnODc ? "ALERTA" : "NORMAL";
        String resumenSeguridad = posibleVpnODc
                ? "Esta IP pertenece a un datacenter, nube o proveedor frecuentemente asociado a VPN/Proxy. Verifica que coincida con el GPS del dispositivo."
                : "Conexión pública de proveedor estándar (enriquecida con RDAP oficial y DNS inverso). La ubicación por IP tiene precisión a nivel de ciudad.";

        IpInfoResponse resultado = new IpInfoResponse(
                geo.ip != null ? geo.ip : ip,
                geo.version != null ? geo.version : version,
                false,
                geo.pais,
                geo.codigoPais,
                geo.bandera,
                geo.region,
                geo.ciudad,
                geo.codigoPostal,
                geo.latitud,
                geo.longitud,
                geo.zonaHoraria,
                geo.utcOffset,
                geo.asn,
                geo.isp,
                geo.organizacion != null ? geo.organizacion : rdap.titular,
                geo.dominio,
                tipoRed,
                posibleVpnODc,
                nivelSeguridad,
                resumenSeguridad,
                ptr,
                rdap.bloqueCidr,
                rdap.nombreRed,
                rdap.titular,
                rdap.contactoAbuso,
                rdap.registroRegional,
                geo.fuente
        );

        if (cache.size() >= MAX_CACHE_SIZE) {
            cache.clear();
        }
        cache.put(ip, new CacheEntry(resultado, Instant.now().plusSeconds(CACHE_TTL_SEGUNDOS)));
        return resultado;
    }

    private GeoDatos consultarGeoIp(String ip, String version) {
        if (!ipinfoToken.isEmpty()) {
            try {
                return consultarIpInfo(ip, version);
            } catch (Exception ex) {
                log.warn("ipinfo.io falló para {}, usando respaldo ipwho.is: {}", ip, ex.getMessage());
            }
        }
        return consultarIpWhoIs(ip, version);
    }

    private GeoDatos consultarIpInfo(String ip, String version) throws Exception {
        String url = "https://ipinfo.io/" + URLEncoder.encode(ip, StandardCharsets.UTF_8)
                + "?token=" + URLEncoder.encode(ipinfoToken, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(3))
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        Double lat = null;
        Double lon = null;
        String loc = textoONull(root.path("loc"));
        if (loc != null && loc.contains(",")) {
            String[] parts = loc.split(",");
            if (parts.length == 2) {
                lat = Double.parseDouble(parts[0].trim());
                lon = Double.parseDouble(parts[1].trim());
            }
        }

        String orgRaw = textoONull(root.path("org"));
        String asn = null;
        String orgNombre = orgRaw;
        if (orgRaw != null && orgRaw.startsWith("AS")) {
            int sp = orgRaw.indexOf(' ');
            if (sp > 2) {
                asn = orgRaw.substring(0, sp);
                orgNombre = orgRaw.substring(sp + 1).trim();
            }
        }

        JsonNode privacy = root.path("privacy");
        boolean vpn = privacy.path("vpn").asBoolean(false)
                || privacy.path("proxy").asBoolean(false)
                || privacy.path("tor").asBoolean(false)
                || privacy.path("hosting").asBoolean(false);

        String codigoPais = textoONull(root.path("country"));
        return new GeoDatos(
                textoONull(root.path("ip")),
                version,
                codigoPais,
                codigoPais,
                banderaDesdeCodigo(codigoPais),
                textoONull(root.path("region")),
                textoONull(root.path("city")),
                textoONull(root.path("postal")),
                lat,
                lon,
                textoONull(root.path("timezone")),
                null,
                asn,
                orgNombre,
                orgNombre,
                null,
                vpn,
                "ipinfo.io"
        );
    }

    private GeoDatos consultarIpWhoIs(String ip, String version) {
        try {
            String url = "https://ipwho.is/" + URLEncoder.encode(ip, StandardCharsets.UTF_8) + "?lang=es";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .header("User-Agent", "GeolocalizadorApp/1.0 (ip-inspector)")
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
                log.warn("Proveedor GeoIP devolvió HTTP {} para {}", response.statusCode(), ip);
                throw new IllegalStateException("No se pudo obtener información del servicio GeoIP en este momento.");
            }

            JsonNode root = objectMapper.readTree(response.body());
            if (!root.path("success").asBoolean(false)) {
                String msg = root.path("message").asText("IP no disponible para consulta.");
                throw new IllegalArgumentException("No se pudo consultar la IP: " + msg);
            }

            JsonNode conn = root.path("connection");
            JsonNode tz = root.path("timezone");
            JsonNode flag = root.path("flag");

            String asnNum = conn.path("asn").asText("");
            String asn = asnNum.isBlank() || "0".equals(asnNum) ? null : "AS" + asnNum;

            return new GeoDatos(
                    textoONull(root.path("ip")),
                    textoONull(root.path("type")) != null ? root.path("type").asText() : version,
                    textoONull(root.path("country")),
                    textoONull(root.path("country_code")),
                    textoONull(flag.path("emoji")),
                    textoONull(root.path("region")),
                    textoONull(root.path("city")),
                    textoONull(root.path("postal")),
                    numeroONull(root.path("latitude")),
                    numeroONull(root.path("longitude")),
                    textoONull(tz.path("id")),
                    textoONull(tz.path("utc")),
                    asn,
                    textoONull(conn.path("isp")),
                    textoONull(conn.path("org")),
                    textoONull(conn.path("domain")),
                    false,
                    "ipwho.is"
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Error consultando GeoIP para {}: {}", ip, ex.getMessage());
            throw new IllegalStateException("No se pudo conectar con el servicio externo de información IP.");
        }
    }

    private RdapDatos consultarRdapOficial(String ip) {
        try {
            String url = "https://rdap.org/ip/" + URLEncoder.encode(ip, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .header("User-Agent", "GeolocalizadorApp/1.0 (rdap-lookup)")
                    .header("Accept", "application/rdap+json, application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
                return RdapDatos.VACIO;
            }

            JsonNode root = objectMapper.readTree(response.body());
            String nombreRed = textoONull(root.path("name"));
            String cidr = extraerCidr(root);
            String registro = detectarRegistroRegional(response.uri(), textoONull(root.path("port43")));

            String[] holderYAbuse = new String[2]; // [0]=titular, [1]=abuseEmail
            extraerEntidadesRdap(root.path("entities"), holderYAbuse);

            return new RdapDatos(cidr, nombreRed, holderYAbuse[0], holderYAbuse[1], registro);
        } catch (Exception ex) {
            log.debug("RDAP no disponible para {}: {}", ip, ex.getMessage());
            return RdapDatos.VACIO;
        }
    }

    private static String extraerCidr(JsonNode root) {
        JsonNode cidrs = root.path("cidr0_cidrs");
        if (cidrs.isArray() && !cidrs.isEmpty()) {
            JsonNode first = cidrs.get(0);
            String prefix = textoONull(first.path("v4prefix"));
            if (prefix == null) prefix = textoONull(first.path("v6prefix"));
            int length = first.path("length").asInt(-1);
            if (prefix != null && length >= 0) {
                return prefix + "/" + length;
            }
        }
        String start = textoONull(root.path("startAddress"));
        String end = textoONull(root.path("endAddress"));
        if (start != null && end != null) {
            return start + " – " + end;
        }
        return textoONull(root.path("handle"));
    }

    private static void extraerEntidadesRdap(JsonNode entities, String[] out) {
        if (entities == null || !entities.isArray()) return;
        for (JsonNode ent : entities) {
            boolean esAbuse = false;
            boolean esTitular = false;
            JsonNode roles = ent.path("roles");
            if (roles.isArray()) {
                for (JsonNode r : roles) {
                    String role = r.asText("").toLowerCase(Locale.ROOT);
                    if (role.contains("abuse")) esAbuse = true;
                    if (role.contains("registrant") || role.contains("administrative") || role.contains("technical")) {
                        esTitular = true;
                    }
                }
            }

            JsonNode vcard = ent.path("vcardArray");
            if (vcard.isArray() && vcard.size() >= 2 && vcard.get(1).isArray()) {
                for (JsonNode prop : vcard.get(1)) {
                    if (!prop.isArray() || prop.size() < 4) continue;
                    String key = prop.get(0).asText("");
                    String val = textoONull(prop.get(3));
                    if (val == null) continue;
                    if ("fn".equals(key) && (out[0] == null || esTitular)) {
                        if (out[0] == null) out[0] = val;
                    } else if ("email".equals(key) && (esAbuse || val.toLowerCase(Locale.ROOT).contains("abuse"))) {
                        if (out[1] == null) out[1] = val;
                    }
                }
            }
            extraerEntidadesRdap(ent.path("entities"), out);
        }
    }

    private static String detectarRegistroRegional(URI finalUri, String port43) {
        String fuente = ((finalUri != null ? finalUri.toString() : "") + " " + noNulo(port43)).toLowerCase(Locale.ROOT);
        if (fuente.contains("lacnic")) return "LACNIC (Latinoamérica y Caribe)";
        if (fuente.contains("arin")) return "ARIN (Norteamérica)";
        if (fuente.contains("ripe")) return "RIPE NCC (Europa / Medio Oriente)";
        if (fuente.contains("apnic")) return "APNIC (Asia-Pacífico)";
        if (fuente.contains("afrinic")) return "AFRINIC (África)";
        return null;
    }

    private static String resolverPtr(InetAddress address, String ipOriginal) {
        try {
            String host = address.getCanonicalHostName();
            if (host == null || host.isBlank() || host.equalsIgnoreCase(ipOriginal) || host.equalsIgnoreCase(address.getHostAddress())) {
                return null;
            }
            return host;
        } catch (Exception ex) {
            return null;
        }
    }

    private static String banderaDesdeCodigo(String code) {
        if (code == null || code.length() != 2) return null;
        String upper = code.toUpperCase(Locale.ROOT);
        int first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6;
        int second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6;
        return new String(Character.toChars(first)) + new String(Character.toChars(second));
    }

    private static boolean esIpPrivadaOReservada(InetAddress addr) {
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isSiteLocalAddress()
                || addr.isLinkLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            if (b0 == 100 && b1 >= 64 && b1 <= 127) {
                return true;
            }
        } else if (bytes.length == 16) {
            int b0 = bytes[0] & 0xFE;
            if (b0 == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private static String textoONull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String val = node.asText("").trim();
        return val.isEmpty() ? null : val;
    }

    private static Double numeroONull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull() || !node.isNumber()) return null;
        return node.asDouble();
    }

    private static String noNulo(String s) {
        return s == null ? "" : s;
    }

    private record GeoDatos(
            String ip, String version, String pais, String codigoPais, String bandera,
            String region, String ciudad, String codigoPostal, Double latitud, Double longitud,
            String zonaHoraria, String utcOffset, String asn, String isp, String organizacion,
            String dominio, boolean vpnDetectada, String fuente
    ) {
    }

    private record RdapDatos(
            String bloqueCidr, String nombreRed, String titular, String contactoAbuso, String registroRegional
    ) {
        static final RdapDatos VACIO = new RdapDatos(null, null, null, null, null);
    }

    private record CacheEntry(IpInfoResponse valor, Instant expiraEn) {
    }
}
