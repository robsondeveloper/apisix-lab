package br.gov.mt.pjc.apisixlab.features.balanceamento.dtos;

import java.util.List;
import java.util.Map;

/** Upstream lab-whoami: algoritmo, pesos, health checks e o estado dos nós. */
public record BalanceamentoDto(String tipo, String chave, Map<String, Integer> pesos, boolean healthCheckAtivo, boolean healthCheckPassivo,
                               List<NoSaudeDto> nos) {
}
