package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import java.util.List;

/** Um serviço: upstream + plugins reaproveitados por várias rotas. */
public record ServicoResumoDto(String id, String upstreamId, List<String> plugins) {
}
