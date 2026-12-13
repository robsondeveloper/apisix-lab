package br.gov.mt.pjc.apisixlab.features.metricas.dtos;

import java.util.List;
import java.util.Map;

/**
 * Métricas lidas do exportador Prometheus do APISIX. status = apisix_http_status por rota e código;
 * latencia = soma/contagem de apisix_http_latency (ms médios) por rota e tipo (request, upstream, apisix);
 * banda = apisix_bandwidth por rota e direção (ingress, egress).
 */
public record MetricasDto(List<SerieDto> status, List<SerieDto> latencia, List<SerieDto> banda, boolean etcdAlcancavel,
                          Map<String, Double> conexoes, int linhas, String texto) {
}
