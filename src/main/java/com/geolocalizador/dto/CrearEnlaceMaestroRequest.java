package com.geolocalizador.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearEnlaceMaestroRequest(
        @NotBlank(message = "El nombre del enlace maestro es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String nombre,

        @NotBlank(message = "El país es obligatorio")
        @Size(max = 80, message = "El país no puede superar 80 caracteres")
        String pais,

        @NotBlank(message = "La zona es obligatoria")
        @Size(max = 100, message = "La zona no puede superar 100 caracteres")
        String zona,

        @NotBlank(message = "El PIN de seguridad es obligatorio")
        @Size(min = 4, max = 20, message = "El PIN debe tener entre 4 y 20 caracteres")
        String pin,

        @Min(value = 1, message = "La duración mínima es 1 hora")
        @Max(value = 720, message = "La duración máxima es 720 horas (30 días)")
        Integer horasExpiracion,

        @Min(value = 1, message = "El límite mínimo es 1 dispositivo")
        @Max(value = 5000, message = "El límite máximo es 5000 dispositivos")
        Integer maxUsos
) {
    public int horasExpiracionEfectivas() {
        return horasExpiracion != null ? horasExpiracion : 24;
    }

    public int maxUsosEfectivos() {
        return maxUsos != null ? maxUsos : 100;
    }
}
