package br.gov.mt.pjc.apisixlab.features.limites.dtos;

/** Uma chave de contador no Valkey. */
public record ChaveValkeyDto(String chave, String tipo, String valor, long ttlSegundos) {
}
