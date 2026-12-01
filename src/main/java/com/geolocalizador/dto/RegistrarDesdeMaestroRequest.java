package com.geolocalizador.dto;

import jakarta.validation.constraints.*;

public record RegistrarDesdeMaestroRequest(
        @NotBlank(message = "El PIN de seguridad es obligatorio")
        @Size(min = 4, max = 20, message = "PIN inválido")
        String pin,

        @Size(max = 120, message = "La etiqueta no puede superar 120 caracteres")
        String etiquetaOpcional,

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

        @Size(max = 40)
        String tipoDispositivo,

        @Size(max = 80)
        String sistemaOperativo,

        @Size(max = 80)
        String navegador,

        @Size(max = 40)
        String resolucionPantalla,

        @Size(max = 80)
        String zonaHoraria,

        @Size(max = 32)
        String idioma
) {
}
