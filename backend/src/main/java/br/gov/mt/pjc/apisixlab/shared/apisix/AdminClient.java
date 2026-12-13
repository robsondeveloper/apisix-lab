package br.gov.mt.pjc.apisixlab.shared.apisix;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.MissingNode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cliente da Admin API do APISIX ({@code /apisix/admin/routes}, {@code upstreams}, {@code services},
 * {@code consumers}, {@code plugin_configs}, {@code global_rules}, {@code plugins}). Cada escrita vai para o
 * etcd e chega aos workers pelo watch, sem reload. A CLI equivalente usa {@code $APISIX_ADMIN_KEY}.
 */
@ApplicationScoped
public class AdminClient extends ClienteHttp {

    public static final String BASE = "/apisix/admin";

    @ConfigProperty(name = "apisix.admin-url")
    String url;

    @ConfigProperty(name = "apisix.admin-key")
    String adminKey;

    @ConfigProperty(name = "apisix.timeout", defaultValue = "15s")
    Duration timeout;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_ADMIN;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "admin key (role admin)";
    }

    @Override
    protected String servico() {
        return "APISIX";
    }

    @Override
    protected Duration timeoutPadrao() {
        return timeout;
    }

    @Override
    protected Map<String, String> cabecalhosFixos() {
        return Map.of("X-API-KEY", adminKey);
    }

    @Override
    protected String cli(Requisicao requisicao) {
        return CliUtils.curlAdmin(requisicao.getMetodo(), requisicao.getCaminho(), requisicao.getCorpo());
    }

    public String adminKey() {
        return adminKey;
    }

    /** "/apisix/admin/routes/lab-produtos". */
    public static String caminho(String tipo, String id) {
        return BASE + "/" + tipo + (id == null ? "" : "/" + id);
    }

    /** value do objeto, ou MissingNode quando não existe (404). */
    public JsonNode ler(String tipo, String id) {
        RespostaHttp resposta = exigir(Requisicao.get(caminho(tipo, id)).aceitar(404));
        return resposta.getStatus() == 404 ? MissingNode.getInstance() : resposta.getJson().path("value");
    }

    /** value do objeto gravado (PUT com id fixo: idempotente). */
    public JsonNode gravar(String tipo, String id, JsonNode corpo) {
        return exigir(Requisicao.put(caminho(tipo, id), corpo)).getJson().path("value");
    }

    /** PATCH: mescla o JSON enviado; um campo null remove o campo. */
    public JsonNode alterar(String tipo, String id, JsonNode corpo) {
        return exigir(Requisicao.patch(caminho(tipo, id), corpo)).getJson().path("value");
    }

    /** true quando apagou, false quando já não existia. */
    public boolean apagar(String tipo, String id) {
        return exigir(Requisicao.delete(caminho(tipo, id)).aceitar(404)).getStatus() != 404;
    }

    /** Lista (formato v3: {"total": N, "list": [{"key", "value", ...}]}): devolve os value. */
    public List<JsonNode> listar(String tipo) {
        JsonNode lista = exigir(Requisicao.get(caminho(tipo, null))).getJson().path("list");
        List<JsonNode> valores = new ArrayList<>();
        for (JsonNode item : lista.values()) {
            valores.add(item.path("value"));
        }
        return valores;
    }
}
