package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import java.util.Map;

/**
 * Tempos de um modo de validação: a primeira requisição de cada token novo (sem cache: na introspecção,
 * uma ida ao Keycloak) e as seguintes com o mesmo token (resultado em cache no APISIX).
 */
public record MedicaoDto(double primeiraMs, double seguintesMs, Map<String, Integer> status) {
}
