package br.gov.mt.pjc.apisixlab.shared.apisix;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Monta o JSON das rotas do lab (as mesmas peças em todos os módulos). */
public final class ModeloRotas {

    private ModeloRotas() {
    }

    /**
     * Rota {@code uri} → {@code upstreamId}. Com {@code prefixo} ("/httpbin"), um proxy-rewrite tira o prefixo
     * antes de chegar ao upstream ({@code regex_uri: ["^/httpbin/(.*)", "/$1"]}). Sem isso o httpbin receberia
     * /httpbin/headers e responderia 404 (o 404 seria do upstream, não do gateway).
     */
    public static ObjectNode rota(JsonMapper json, String id, String uri, String upstreamId, String prefixo, String descricao) {
        ObjectNode rota = json.createObjectNode();
        rota.put("name", id);
        rota.put("desc", descricao);
        rota.put("uri", uri);
        rota.put("upstream_id", upstreamId);
        ObjectNode plugins = rota.putObject("plugins");
        if (prefixo != null) {
            plugins.set("proxy-rewrite", reescrita(json, prefixo, "/$1"));
        }
        return rota;
    }

    /** {"regex_uri": ["^<prefixo>/(.*)", "<destino>"]}. */
    public static ObjectNode reescrita(JsonMapper json, String prefixo, String destino) {
        ObjectNode reescrita = json.createObjectNode();
        reescrita.putArray("regex_uri").add("^" + prefixo + "/(.*)").add(destino);
        return reescrita;
    }

    /** Upstream roundrobin com um ou mais nós de peso 1. */
    public static ObjectNode upstream(JsonMapper json, String id, String descricao, String... nos) {
        ObjectNode upstream = json.createObjectNode();
        upstream.put("name", id);
        upstream.put("desc", descricao);
        upstream.put("type", "roundrobin");
        ObjectNode nodes = upstream.putObject("nodes");
        for (String no : nos) {
            nodes.put(no, 1);
        }
        return upstream;
    }
}
