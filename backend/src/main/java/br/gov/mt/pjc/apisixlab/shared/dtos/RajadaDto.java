package br.gov.mt.pjc.apisixlab.shared.dtos;

import java.util.List;
import java.util.Map;

/** Várias requisições pelo gateway, com a contagem por status e por nó do whoami. */
public record RajadaDto(int total, double duracaoMs, Map<String, Integer> porStatus, Map<String, Integer> porServidor,
                        List<RespostaGatewayDto> respostas) {
}
