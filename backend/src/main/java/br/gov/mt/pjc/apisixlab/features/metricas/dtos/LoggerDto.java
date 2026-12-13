package br.gov.mt.pjc.apisixlab.features.metricas.dtos;

/** Global rule lab-logs: http-logger mandando lotes ao backend. */
public record LoggerDto(boolean ativo, int lote, int esperaSegundos) {
}
