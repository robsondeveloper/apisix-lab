package br.gov.mt.pjc.apisixlab.features.plugins.services;

import br.gov.mt.pjc.apisixlab.features.plugins.dtos.EstadoPluginsDto;
import br.gov.mt.pjc.apisixlab.features.plugins.dtos.GlobalRequestDto;
import br.gov.mt.pjc.apisixlab.features.plugins.dtos.PluginsRotaRequestDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import br.gov.mt.pjc.apisixlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Módulo 4: plugins de transformação na rota lab-plugins (/plugins/* → httpbin), reaproveitados por um plugin
 * config (lab-padrao) e aplicados a tudo por uma global rule (lab-plugins-global).
 */
@ApplicationScoped
public class PluginsService {

    @Inject
    AdminClient admin;

    @Inject
    JsonMapper json;

    /** Rota inicial: só o proxy-rewrite que tira o prefixo /plugins. */
    public ObjectNode rotaPadrao() {
        return ModeloRotas.rota(json, Lab.ROTA_PLUGINS, "/plugins/*", Lab.UPSTREAM_HTTPBIN, "/plugins",
                "módulo 4: plugins de transformação (/plugins/headers → httpbin /headers)");
    }

    /** Plugin config lab-padrao: response-rewrite com X-Plugin-Config e cors, reaproveitáveis por várias rotas. */
    public ObjectNode pluginConfigPadrao() {
        ObjectNode config = json.createObjectNode();
        config.put("desc", "plugins reaproveitados por várias rotas (módulo 4)");
        ObjectNode plugins = config.putObject("plugins");
        plugins.putObject("response-rewrite").putObject("headers").putObject("set").put("X-Plugin-Config", Lab.PLUGIN_CONFIG_PADRAO);
        plugins.putObject("cors");
        return config;
    }

    public EstadoPluginsDto estado() {
        JsonNode lista = admin.exigir(Requisicao.get(AdminClient.BASE + "/plugins/list")).getJson();
        List<String> disponiveis = new ArrayList<>();
        lista.values().forEach(nome -> disponiveis.add(nome.asString()));
        JsonNode rota = admin.ler("routes", Lab.ROTA_PLUGINS);
        JsonNode config = admin.ler("plugin_configs", Lab.PLUGIN_CONFIG_PADRAO);
        JsonNode global = admin.ler("global_rules", Lab.GLOBAL_PLUGINS);
        return new EstadoPluginsDto(disponiveis, rota.path("plugins"), JsonUtils.texto(rota, "plugin_config_id"),
                config.path("plugins"), global.isMissingNode() ? null : global.path("plugins"));
    }

    public EstadoPluginsDto configurarRota(PluginsRotaRequestDto pedido) {
        ObjectNode rota = rotaPadrao();
        ObjectNode plugins = (ObjectNode) rota.get("plugins");
        if (pedido.cabecalhoUpstream() != null) {
            ((ObjectNode) plugins.get("proxy-rewrite")).putObject("headers").putObject("set")
                    .put(pedido.cabecalhoUpstream().nome(), pedido.cabecalhoUpstream().valor());
        }
        if (pedido.cabecalhoResposta() != null) {
            plugins.putObject("response-rewrite").putObject("headers").putObject("set")
                    .put(pedido.cabecalhoResposta().nome(), pedido.cabecalhoResposta().valor());
        }
        if (pedido.cors()) {
            plugins.putObject("cors");
        }
        if (pedido.usarPluginConfig()) {
            rota.put("plugin_config_id", Lab.PLUGIN_CONFIG_PADRAO);
        }
        admin.gravar("routes", Lab.ROTA_PLUGINS, rota);
        return estado();
    }

    public EstadoPluginsDto configurarGlobal(GlobalRequestDto pedido) {
        if (pedido.ativo()) {
            ObjectNode global = json.createObjectNode();
            global.putObject("plugins").putObject("response-rewrite").putObject("headers").putObject("set")
                    .put("X-Gateway", pedido.valor() == null || pedido.valor().isBlank() ? "global" : pedido.valor());
            admin.gravar("global_rules", Lab.GLOBAL_PLUGINS, global);
        } else {
            admin.apagar("global_rules", Lab.GLOBAL_PLUGINS);
        }
        return estado();
    }

    /** JSON Schema do plugin na versão em execução (GET /apisix/admin/plugins/{nome}). */
    public JsonNode schema(String nome) {
        String caminho = AdminClient.BASE + "/plugins/" + nome;
        return admin.exigir(Requisicao.get(caminho).cli(CliUtils.curlAdmin("GET", caminho, null) + " | jq")).getJson();
    }
}
