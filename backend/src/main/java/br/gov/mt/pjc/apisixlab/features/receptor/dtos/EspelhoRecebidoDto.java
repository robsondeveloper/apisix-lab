package br.gov.mt.pjc.apisixlab.features.receptor.dtos;

import java.util.Map;

/** Uma cópia enviada pelo proxy-mirror (a resposta dela é descartada pelo APISIX). */
public record EspelhoRecebidoDto(String momento, String metodo, String caminho, Map<String, String> cabecalhos, String corpo) {
}
