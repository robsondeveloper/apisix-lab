package br.gov.mt.pjc.apisixlab.features.canary.dtos;

import tools.jackson.databind.JsonNode;

/** Modo de tráfego da rota lab-canary. */
public record EstadoCanaryDto(String modo, int pesoV2, String upstreamAtivo, boolean espelho, JsonNode rota) {
}
