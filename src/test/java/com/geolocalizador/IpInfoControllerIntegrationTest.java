package com.geolocalizador;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IpInfoControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void detectaIpPrivadaYLocalSinLlamadasExternas() throws Exception {
        mockMvc.perform(get("/api/ip").param("ip", "127.0.0.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ip").value("127.0.0.1"))
                .andExpect(jsonPath("$.version").value("IPv4"))
                .andExpect(jsonPath("$.esPrivada").value(true))
                .andExpect(jsonPath("$.nivelSeguridad").value("PRIVADA"));

        mockMvc.perform(get("/api/ip").param("ip", "192.168.1.50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.esPrivada").value(true))
                .andExpect(jsonPath("$.nivelSeguridad").value("PRIVADA"));

        mockMvc.perform(get("/api/ip").param("ip", "::1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("IPv6"))
                .andExpect(jsonPath("$.esPrivada").value(true));
    }

    @Test
    void rechazaHostnamesOFormatosInvalidosAntiSsrf() throws Exception {
        mockMvc.perform(get("/api/ip").param("ip", "google.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("inválido")));

        mockMvc.perform(get("/api/ip").param("ip", "http://169.254.169.254/latest"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("inválido")));
    }
}
