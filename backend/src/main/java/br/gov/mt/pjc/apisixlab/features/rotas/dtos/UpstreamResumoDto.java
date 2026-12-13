package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import java.util.Map;

/** Um upstream: tipo de balanceamento e nós com peso. */
public record UpstreamResumoDto(String id, String tipo, Map<String, Integer> nos) {
}
