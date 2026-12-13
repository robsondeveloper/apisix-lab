package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

/** Badge de status: ATIVO, DEGRADADO ou INDISPONIVEL. */
public record SaudeDto(String estado, String versao, double latenciaMs, String detalhe) {
}
