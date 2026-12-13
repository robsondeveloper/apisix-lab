package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import tools.jackson.databind.JsonNode;

import java.util.List;

/** Como a rota lab-auth está protegida e quais consumers existem. */
public record EstadoAutenticacaoDto(String modo, String validacao, boolean esconderCredencial, JsonNode rota, List<ConsumerResumoDto> consumers) {
}
