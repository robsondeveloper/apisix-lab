package br.gov.mt.pjc.apisixlab.features.opa.dtos;

import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import tools.jackson.databind.JsonNode;

/** O input que o plugin opa envia (reconstruído), a decisão do OPA e a requisição real pelo gateway. */
public record TesteOpaDto(JsonNode input, JsonNode decisao, RespostaGatewayDto gateway) {
}
