package br.gov.mt.pjc.apisixlab.features.receptor.dtos;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;

import java.util.List;

/** O que vai pelo SSE: LOG (um lote do http-logger), ESPELHO (uma cópia do proxy-mirror) ou PING. */
public record EventoReceptorDto(String tipo, String momento, String resumo, List<LogRecebidoDto> logs, EspelhoRecebidoDto espelho,
                                ChamadaDto chamada) {
}
