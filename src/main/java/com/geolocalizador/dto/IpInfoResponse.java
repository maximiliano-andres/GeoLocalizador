package com.geolocalizador.dto;

public record IpInfoResponse(
        String ip,
        String version,
        boolean esPrivada,
        String pais,
        String codigoPais,
        String bandera,
        String region,
        String ciudad,
        String codigoPostal,
        Double latitud,
        Double longitud,
        String zonaHoraria,
        String utcOffset,
        String asn,
        String isp,
        String organizacion,
        String dominio,
        String tipoRed,
        boolean posibleVpnODatacenter,
        String nivelSeguridad,
        String resumenSeguridad,
        String hostnamePtr,
        String bloqueCidr,
        String nombreRedRdap,
        String titularRdap,
        String contactoAbuso,
        String registroRegional,
        String fuenteGeoIp
) {
}
