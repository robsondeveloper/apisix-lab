package br.gov.mt.pjc.apisixlab.shared.dtos;

import java.util.Map;

/**
 * Uma requisição feita pelo backend através do gateway. {@code recusadaPeloGateway} é true quando a resposta
 * saiu do APISIX sem chegar ao upstream (sem o cabeçalho X-APISIX-Upstream-Status).
 */
public record RespostaGatewayDto(String metodo, String caminho, int status, double duracaoMs, Map<String, String> cabecalhos,
                                 String corpo, String servidor, boolean recusadaPeloGateway) {
}
