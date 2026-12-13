package br.gov.mt.pjc.apisixlab.features.resiliencia.services;

import br.gov.mt.pjc.apisixlab.features.resiliencia.dtos.EstadoResilienciaDto;
import br.gov.mt.pjc.apisixlab.features.resiliencia.dtos.ResilienciaRequestDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Módulo 9: timeout da rota, retries do upstream e api-breaker (circuit breaker) contra o httpbin, que sabe
 * atrasar (/delay/3) e falhar (/status/500).
 */
@ApplicationScoped
public class ResilienciaService {

    @Inject
    AdminClient admin;

    @Inject
    JsonMapper json;

    public static final ResilienciaRequestDto PADRAO = new ResilienciaRequestDto(1, 0, true, 3, 10, 503);

    /** Upstream próprio (httpbin) para os retries não afetarem os outros módulos. */
    public ObjectNode upstream(int retries) {
        ObjectNode upstream = ModeloRotas.upstream(json, Lab.UPSTREAM_RESILIENCIA, "módulo 9: httpbin com retries", Lab.NO_HTTPBIN);
        upstream.put("retries", retries);
        upstream.put("retry_timeout", 0);
        return upstream;
    }

    public ObjectNode rotaPadrao() {
        return rota(PADRAO);
    }

    public EstadoResilienciaDto estado() {
        JsonNode rota = admin.ler("routes", Lab.ROTA_RESILIENCIA);
        JsonNode upstream = admin.ler("upstreams", Lab.UPSTREAM_RESILIENCIA);
        JsonNode disjuntor = rota.path("plugins").path("api-breaker");
        return new EstadoResilienciaDto(rota.path("timeout").path("read").asInt(PADRAO.timeoutSegundos()),
                upstream.path("retries").asInt(0), !disjuntor.isMissingNode(),
                disjuntor.path("unhealthy").path("failures").asInt(PADRAO.falhas()),
                disjuntor.path("max_breaker_sec").asInt(PADRAO.maxDisjuntorSegundos()),
                disjuntor.path("break_response_code").asInt(PADRAO.codigoDisjuntor()), rota.path("plugins"), upstream);
    }

    public EstadoResilienciaDto configurar(ResilienciaRequestDto pedido) {
        admin.gravar("upstreams", Lab.UPSTREAM_RESILIENCIA, upstream(pedido.retries()));
        admin.gravar("routes", Lab.ROTA_RESILIENCIA, rota(pedido));
        return estado();
    }

    private ObjectNode rota(ResilienciaRequestDto pedido) {
        ObjectNode rota = ModeloRotas.rota(json, Lab.ROTA_RESILIENCIA, "/resiliencia/*", Lab.UPSTREAM_RESILIENCIA, "/resiliencia",
                "módulo 9: timeout, retries e circuit breaker (/resiliencia/delay/3 → httpbin)");
        // Timeout da ROTA (vale mais que o do upstream): conectar, enviar e esperar a resposta
        rota.putObject("timeout").put("connect", pedido.timeoutSegundos()).put("send", pedido.timeoutSegundos())
                .put("read", pedido.timeoutSegundos());
        if (pedido.disjuntor()) {
            ObjectNode disjuntor = ((ObjectNode) rota.get("plugins")).putObject("api-breaker");
            disjuntor.put("break_response_code", pedido.codigoDisjuntor());
            disjuntor.put("break_response_body", "{\"mensagem\":\"circuito aberto: o upstream falhou demais, tente mais tarde\"}");
            disjuntor.putArray("break_response_headers").addObject().put("key", "Content-Type").put("value", "application/json");
            disjuntor.put("max_breaker_sec", pedido.maxDisjuntorSegundos());
            ObjectNode doente = disjuntor.putObject("unhealthy");
            doente.putArray("http_statuses").add(500).add(502).add(503).add(504);
            doente.put("failures", pedido.falhas());
            ObjectNode saudavel = disjuntor.putObject("healthy");
            saudavel.putArray("http_statuses").add(200);
            saudavel.put("successes", 1);
        }
        return rota;
    }
}
