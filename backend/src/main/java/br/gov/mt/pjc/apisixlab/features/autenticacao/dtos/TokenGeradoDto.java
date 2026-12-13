package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import tools.jackson.databind.JsonNode;

/** Token inteiro (exceção didática: a tela o usa nas requisições), cabeçalho e payload decodificados. */
public record TokenGeradoDto(String token, JsonNode cabecalho, JsonNode payload) {
}
