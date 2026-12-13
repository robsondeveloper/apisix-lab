package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import java.util.List;

/** Rotas, upstreams e serviços cadastrados. */
public record RecursosDto(List<RotaResumoDto> rotas, List<UpstreamResumoDto> upstreams, List<ServicoResumoDto> servicos) {
}
