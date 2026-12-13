package br.gov.mt.pjc.apisixlab.features.limites.dtos;

import tools.jackson.databind.JsonNode;

/** Qual plugin de limite está na rota lab-limites e com que configuração. */
public record EstadoLimitesDto(String plugin, JsonNode configuracao) {
}
