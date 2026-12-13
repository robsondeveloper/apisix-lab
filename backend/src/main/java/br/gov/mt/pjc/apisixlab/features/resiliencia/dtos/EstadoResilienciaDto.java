package br.gov.mt.pjc.apisixlab.features.resiliencia.dtos;

import tools.jackson.databind.JsonNode;

/** Timeouts, retries e circuit breaker da rota lab-resiliencia. */
public record EstadoResilienciaDto(int timeoutSegundos, int retries, boolean disjuntor, int falhas, int maxDisjuntorSegundos,
                                   int codigoDisjuntor, JsonNode rota, JsonNode upstream) {
}
