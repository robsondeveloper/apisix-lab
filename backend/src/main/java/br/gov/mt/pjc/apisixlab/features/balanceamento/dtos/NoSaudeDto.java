package br.gov.mt.pjc.apisixlab.features.balanceamento.dtos;

import java.util.Map;

/** Estado de um nó segundo o health check (Control API). */
public record NoSaudeDto(String no, String ip, String estado, Map<String, Integer> contadores) {
}
