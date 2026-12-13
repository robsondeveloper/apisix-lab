package br.gov.mt.pjc.apisixlab.features.metricas.dtos;

/** Um valor agregado de uma métrica: por rota e (quando houver) por código ou tipo. */
public record SerieDto(String rota, String rotulo, double valor) {
}
