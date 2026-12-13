package br.gov.mt.pjc.apisixlab.features.opa.dtos;

import tools.jackson.databind.JsonNode;

/** A política lab-gateway carregada no OPA e os plugins da rota lab-opa. */
public record EstadoOpaDto(String politica, JsonNode rota) {
}
