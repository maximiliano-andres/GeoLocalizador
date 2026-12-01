package com.geolocalizador.controller;

import com.geolocalizador.dto.CrearEnlaceMaestroRequest;
import com.geolocalizador.dto.EnlaceMaestroResponse;
import com.geolocalizador.dto.EnlaceResponse;
import com.geolocalizador.dto.RegistrarDesdeMaestroRequest;
import com.geolocalizador.service.EnlaceMaestroService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/maestros")
public class EnlaceMaestroController {

    private final EnlaceMaestroService maestroService;
    private final String configuredBaseUrl;

    public EnlaceMaestroController(EnlaceMaestroService maestroService,
                                   @Value("${app.base-url:}") String configuredBaseUrl) {
        this.maestroService = maestroService;
        this.configuredBaseUrl = configuredBaseUrl == null ? "" : configuredBaseUrl.trim().replaceAll("/+$", "");
    }

    @PostMapping
    public ResponseEntity<EnlaceMaestroResponse> crear(@Valid @RequestBody CrearEnlaceMaestroRequest request) {
        EnlaceMaestroResponse creado = maestroService.crearMaestro(request, obtenerBaseUrl());
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @GetMapping
    public List<EnlaceMaestroResponse> listar() {
        return maestroService.listarMaestros(obtenerBaseUrl());
    }

    @GetMapping("/{token}")
    public EnlaceMaestroResponse obtenerPorToken(@PathVariable String token) {
        return maestroService.obtenerPorToken(token, obtenerBaseUrl());
    }

    @PostMapping("/{token}/registrar")
    public ResponseEntity<EnlaceResponse> registrarDispositivo(
            @PathVariable String token,
            @Valid @RequestBody RegistrarDesdeMaestroRequest request,
            HttpServletRequest httpRequest) {
        EnlaceResponse registrado = maestroService.registrarDispositivo(
                token,
                request,
                obtenerBaseUrl(),
                extraerIpCliente(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(registrado);
    }

    @PatchMapping("/{token}/revocar")
    public EnlaceMaestroResponse revocar(@PathVariable String token) {
        return maestroService.revocarMaestro(token, obtenerBaseUrl());
    }

    @DeleteMapping("/{token}")
    public ResponseEntity<Void> eliminar(@PathVariable String token) {
        maestroService.eliminarMaestro(token);
        return ResponseEntity.noContent().build();
    }

    private String obtenerBaseUrl() {
        if (!configuredBaseUrl.isEmpty()) {
            return configuredBaseUrl;
        }
        return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
    }

    private static String extraerIpCliente(HttpServletRequest request) {
        if (request == null) return null;
        String cfIp = request.getHeader("CF-Connecting-IP");
        if (cfIp != null && !cfIp.isBlank()) {
            return limitar(cfIp.trim(), 64);
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            String primera = xff.split(",")[0].trim();
            if (!primera.isEmpty()) return limitar(primera, 64);
        }
        String remote = request.getRemoteAddr();
        return (remote != null && !remote.isBlank()) ? limitar(remote.trim(), 64) : null;
    }

    private static String limitar(String valor, int max) {
        return valor.length() > max ? valor.substring(0, max) : valor;
    }
}
