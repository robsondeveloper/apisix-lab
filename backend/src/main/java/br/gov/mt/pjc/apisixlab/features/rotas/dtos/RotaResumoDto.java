package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import java.util.List;

/** Uma rota como a Admin API devolve, resumida. */
public record RotaResumoDto(String id, String uri, List<String> metodos, String host, String upstreamId, String servicoId,
                            String pluginConfigId, List<String> plugins, String atualizadaEm) {
}
