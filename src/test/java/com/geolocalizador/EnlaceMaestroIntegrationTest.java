package com.geolocalizador;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.geolocalizador.repository.EnlaceMaestroRepository;
import com.geolocalizador.repository.EnlaceUbicacionRepository;
import com.geolocalizador.repository.UbicacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class EnlaceMaestroIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EnlaceMaestroRepository maestroRepository;

    @Autowired
    private EnlaceUbicacionRepository enlaceRepository;

    @Autowired
    private UbicacionRepository ubicacionRepository;

    @BeforeEach
    void limpiar() {
        maestroRepository.deleteAll();
        enlaceRepository.deleteAll();
        ubicacionRepository.deleteAll();
    }

    @Test
    void flujoCompletoLinkMaestroConPinSeguroYAutoLlenadoMovil() throws Exception {
        String crearBody = """
                {
                  "nombre": "Flota Móvil CDMX",
                  "pais": "México",
                  "zona": "CDMX Norte",
                  "pin": "987654",
                  "horasExpiracion": 24,
                  "maxUsos": 50
                }
                """;

        String respJson = mockMvc.perform(post("/api/maestros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pais").value("México"))
                .andExpect(jsonPath("$.zona").value("CDMX Norte"))
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.urlMaestro", startsWith("https://geo.ejemplo.com/maestro/")))
                .andExpect(jsonPath("$.pin").doesNotExist())
                .andExpect(jsonPath("$.pinHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(respJson).get("token").asText();

        // Vista móvil hace forward a /maestro.html
        mockMvc.perform(get("/maestro/{token}", token))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/maestro.html"));

        // PIN incorrecto -> 403 Forbidden
        String registroPinMalo = """
                {
                  "pin": "000000",
                  "latitud": 19.4326,
                  "longitud": -99.1332,
                  "precisionMetros": 12.0,
                  "tipoDispositivo": "Móvil",
                  "sistemaOperativo": "Android",
                  "navegador": "Chrome"
                }
                """;
        mockMvc.perform(post("/api/maestros/{token}/registrar", token)
                        .header("CF-Connecting-IP", "200.52.10.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registroPinMalo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("PIN")));

        // PIN correcto -> registra equipo con etiqueta automática, país, zona e IP
        String registroValido = """
                {
                  "pin": "987654",
                  "latitud": 19.4326,
                  "longitud": -99.1332,
                  "precisionMetros": 12.0,
                  "tipoDispositivo": "Móvil",
                  "sistemaOperativo": "Android",
                  "navegador": "Chrome",
                  "resolucionPantalla": "390×844",
                  "zonaHoraria": "America/Mexico_City",
                  "idioma": "es-MX"
                }
                """;
        mockMvc.perform(post("/api/maestros/{token}/registrar", token)
                        .header("CF-Connecting-IP", "200.52.10.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registroValido))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("COMPLETADO"))
                .andExpect(jsonPath("$.etiqueta").value("Móvil Android · CDMX Norte"))
                .andExpect(jsonPath("$.pais").value("México"))
                .andExpect(jsonPath("$.zona").value("CDMX Norte"))
                .andExpect(jsonPath("$.maestroToken").value(token))
                .andExpect(jsonPath("$.ipOrigen").value("200.52.10.99"));

        // Verifica contador actualizado en el maestro
        mockMvc.perform(get("/api/maestros/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usosActuales").value(1));
    }

    @Test
    void revocarYEliminarLinkMaestroBloqueaNuevosRegistros() throws Exception {
        String crearBody = """
                {
                  "nombre": "Soporte Santiago",
                  "pais": "Chile",
                  "zona": "Providencia",
                  "pin": "4455",
                  "horasExpiracion": 8,
                  "maxUsos": 10
                }
                """;

        String respJson = mockMvc.perform(post("/api/maestros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(respJson).get("token").asText();

        // Revocar
        mockMvc.perform(patch("/api/maestros/{token}/revocar", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.disponible").value(false));

        // Intentar registrar tras revocar -> 400
        String registroBody = """
                {
                  "pin": "4455",
                  "latitud": -33.4378,
                  "longitud": -70.6504
                }
                """;
        mockMvc.perform(post("/api/maestros/{token}/registrar", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registroBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("revocado")));

        // Eliminar -> 204
        mockMvc.perform(delete("/api/maestros/{token}", token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/maestros/{token}", token))
                .andExpect(status().isNotFound());
    }
}
