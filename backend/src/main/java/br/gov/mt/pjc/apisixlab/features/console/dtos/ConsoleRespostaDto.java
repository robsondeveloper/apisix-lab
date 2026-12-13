package br.gov.mt.pjc.apisixlab.features.console.dtos;

import java.util.Map;

/** Resposta crua: status, cabeçalhos relevantes e corpo (mascarado e truncado). */
public record ConsoleRespostaDto(int status, double duracaoMs, Map<String, String> cabecalhos, String corpo) {
}
