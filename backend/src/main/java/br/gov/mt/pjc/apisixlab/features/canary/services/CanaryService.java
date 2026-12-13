package br.gov.mt.pjc.apisixlab.features.canary.services;

import br.gov.mt.pjc.apisixlab.features.canary.dtos.CanaryRequestDto;
import br.gov.mt.pjc.apisixlab.features.canary.dtos.EstadoCanaryDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Módulo 8: lançar a v2 aos poucos. traffic-split desvia uma fatia (por peso ou por regra) para outro upstream;
 * blue-green troca o upstream inteiro; proxy-mirror manda uma cópia de cada requisição ao backend (a resposta
 * da cópia é descartada).
 */
@ApplicationScoped
public class CanaryService {

    @Inject
    AdminClient admin;

    @Inject
    JsonMapper json;

    @ConfigProperty(name = "lab.receptor.url-interna")
    String receptor;

    /** Rota inicial: 90% v1, 10% v2. */
    public ObjectNode rotaPadrao() {
        return rota(new CanaryRequestDto("peso", 10, "v1", false));
    }

    public EstadoCanaryDto estado() {
        JsonNode rota = admin.ler("routes", Lab.ROTA_CANARY);
        JsonNode plugins = rota.path("plugins");
        JsonNode regra = plugins.path("traffic-split").path("rules").path(0);
        String modo;
        int pesoV2 = 0;
        if (regra.isMissingNode()) {
            modo = "blue-green";
        } else if (regra.has("match")) {
            modo = "cabecalho";
        } else {
            modo = "peso";
            for (JsonNode peso : regra.path("weighted_upstreams").values()) {
                if (Lab.UPSTREAM_V2.equals(peso.path("upstream_id").asString(null))) {
                    pesoV2 = peso.path("weight").asInt();
                }
            }
        }
        String ativo = Lab.UPSTREAM_V2.equals(rota.path("upstream_id").asString(null)) ? "v2" : "v1";
        return new EstadoCanaryDto(modo, pesoV2, ativo, plugins.has("proxy-mirror"), plugins);
    }

    public EstadoCanaryDto configurar(CanaryRequestDto pedido) {
        admin.gravar("routes", Lab.ROTA_CANARY, rota(pedido));
        return estado();
    }

    private ObjectNode rota(CanaryRequestDto pedido) {
        String base = "blue-green".equals(pedido.modo()) && "v2".equals(pedido.upstreamAtivo()) ? Lab.UPSTREAM_V2 : Lab.UPSTREAM_V1;
        ObjectNode rota = ModeloRotas.rota(json, Lab.ROTA_CANARY, "/canary/*", base, null,
                "módulo 8: canary, blue-green e espelhamento (/canary/ → whoami)");
        ObjectNode plugins = (ObjectNode) rota.get("plugins");
        if ("peso".equals(pedido.modo())) {
            ArrayNode pesos = plugins.putObject("traffic-split").putArray("rules").addObject().putArray("weighted_upstreams");
            pesos.addObject().put("upstream_id", Lab.UPSTREAM_V2).put("weight", pedido.pesoV2());
            // Sem upstream_id: o restante vai para o upstream da própria rota (v1)
            pesos.addObject().put("weight", 100 - pedido.pesoV2());
        } else if ("cabecalho".equals(pedido.modo())) {
            ObjectNode regra = plugins.putObject("traffic-split").putArray("rules").addObject();
            // Variáveis do NGINX: o cabeçalho X-Canary vira http_x_canary (minúsculas, - vira _)
            regra.putArray("match").addObject().putArray("vars").addArray().add("http_x_canary").add("==").add("sim");
            regra.putArray("weighted_upstreams").addObject().put("upstream_id", Lab.UPSTREAM_V2).put("weight", 1);
        }
        if (pedido.espelho()) {
            ObjectNode espelho = plugins.putObject("proxy-mirror");
            espelho.put("host", receptor);
            espelho.put("path", "/v1/receptor/espelho");
            // prefix: o caminho original vai depois do path (/v1/receptor/espelho/canary/)
            espelho.put("path_concat_mode", "prefix");
        }
        return rota;
    }
}
