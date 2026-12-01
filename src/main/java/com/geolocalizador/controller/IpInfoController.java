package com.geolocalizador.controller;

import com.geolocalizador.dto.IpInfoResponse;
import com.geolocalizador.service.IpInfoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ip")
public class IpInfoController {

    private final IpInfoService ipInfoService;

    public IpInfoController(IpInfoService ipInfoService) {
        this.ipInfoService = ipInfoService;
    }

    @GetMapping
    public IpInfoResponse consultar(@RequestParam("ip") String ip) {
        return ipInfoService.consultarIp(ip);
    }
}
