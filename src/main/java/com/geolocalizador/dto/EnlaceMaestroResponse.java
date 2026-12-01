package com.geolocalizador.dto;

import com.geolocalizador.model.EnlaceMaestro;

import java.time.Instant;

public record EnlaceMaestroResponse(
        String token,
        String nombre,
        String pais,
        String zona,
        String urlMaestro,
        boolean activo,
        boolean disponible,
        int usosActuales,
        int maxUsos,
        Instant fechaCreacion,
        Instant fechaExpiracion
) {
    public static EnlaceMaestroResponse fromEntity(EnlaceMaestro m, String baseUrl) {
        return new EnlaceMaestroResponse(
                m.getToken(),
                m.getNombre(),
                m.getPais(),
                m.getZona(),
                baseUrl + "/maestro/" + m.getToken(),
                m.isActivo(),
                m.estaDisponible(),
                m.getUsosActuales(),
                m.getMaxUsos(),
                m.getFechaCreacion(),
                m.getFechaExpiracion()
        );
    }
}
