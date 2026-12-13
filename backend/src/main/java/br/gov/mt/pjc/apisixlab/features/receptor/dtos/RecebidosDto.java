package br.gov.mt.pjc.apisixlab.features.receptor.dtos;

import java.util.List;

/** Últimos logs e cópias recebidos (mais recentes primeiro). */
public record RecebidosDto(List<LogRecebidoDto> logs, List<EspelhoRecebidoDto> espelhos, long totalLogs, long totalEspelhos) {
}
