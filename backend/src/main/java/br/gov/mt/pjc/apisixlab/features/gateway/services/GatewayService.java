package br.gov.mt.pjc.apisixlab.features.gateway.services;

import br.gov.mt.pjc.apisixlab.shared.apisix.GatewayClient;
import br.gov.mt.pjc.apisixlab.shared.dtos.RajadaDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import br.gov.mt.pjc.apisixlab.shared.util.IdentidadeUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/** Requisições pelo gateway com a identidade e a CLI montadas a partir dos cabeçalhos. */
@ApplicationScoped
public class GatewayService {

    @Inject
    GatewayClient gateway;

    @Inject
    JsonMapper json;

    public RespostaGatewayDto enviar(String metodo, String caminho, Map<String, String> cabecalhos, String corpo) {
        return gateway.enviar(metodo, caminho, cabecalhos, corpo, IdentidadeUtils.descrever(json, cabecalhos), IdentidadeUtils.paraCli(cabecalhos));
    }

    public RajadaDto rajada(String metodo, String caminho, Map<String, String> cabecalhos, int quantidade, boolean concorrentes) {
        return gateway.rajada(metodo, caminho, cabecalhos, quantidade, concorrentes, IdentidadeUtils.descrever(json, cabecalhos),
                IdentidadeUtils.paraCli(cabecalhos));
    }
}
