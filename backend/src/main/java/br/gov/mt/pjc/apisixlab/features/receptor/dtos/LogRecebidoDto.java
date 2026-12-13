package br.gov.mt.pjc.apisixlab.features.receptor.dtos;

/** Um registro do http-logger, resumido (o APISIX manda muito mais: cabeçalhos, latências, upstream). */
public record LogRecebidoDto(String momento, String rota, String metodo, String uri, Integer status, Double latenciaMs,
                             Double latenciaUpstreamMs, String requestId, String consumer, String upstream, String clienteIp) {
}
