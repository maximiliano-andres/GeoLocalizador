package com.geolocalizador.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ReportarUbicacionRequest(
        @NotNull(message = "La latitud es obligatoria")
        @DecimalMin(value = "-90.0", message = "La latitud debe ser mayor o igual a -90")
        @DecimalMax(value = "90.0", message = "La latitud debe ser menor o igual a 90")
        Double latitud,

        @NotNull(message = "La longitud es obligatoria")
        @DecimalMin(value = "-180.0", message = "La longitud debe ser mayor o igual a -180")
        @DecimalMax(value = "180.0", message = "La longitud debe ser menor o igual a 180")
        Double longitud,

        @PositiveOrZero(message = "La precisión en metros debe ser mayor o igual a 0")
        Double precisionMetros,

        @Size(max = 40, message = "El tipo de dispositivo no puede superar 40 caracteres")
        String tipoDispositivo,

        @Size(max = 80, message = "El sistema operativo no puede superar 80 caracteres")
        String sistemaOperativo,

        @Size(max = 80, message = "El navegador no puede superar 80 caracteres")
        String navegador,

        @Size(max = 40, message = "La resolución de pantalla no puede superar 40 caracteres")
        String resolucionPantalla,

        @Size(max = 80, message = "La zona horaria no puede superar 80 caracteres")
        String zonaHoraria,

        @Size(max = 32, message = "El idioma no puede superar 32 caracteres")
        String idioma
) {
}
