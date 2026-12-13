package br.gov.mt.pjc.apisixlab.features.balanceamento.services;

import br.gov.mt.pjc.apisixlab.features.balanceamento.dtos.BalanceamentoDto;
import br.gov.mt.pjc.apisixlab.features.balanceamento.dtos.BalanceamentoRequestDto;
import br.gov.mt.pjc.apisixlab.features.balanceamento.dtos.NoSaudeDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ControlClient;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Módulo 3: algoritmo de balanceamento, pesos e health checks do upstream lab-whoami (PATCH: só os campos
 * enviados mudam; um campo null remove o campo). O estado dos nós vem da Control API.
 */
@ApplicationScoped
public class BalanceamentoService {

    @Inject
    AdminClient admin;

    @Inject
    ControlClient control;

    @Inject
    JsonMapper json;

    public BalanceamentoDto estado() {
        JsonNode upstream = admin.ler("upstreams", Lab.UPSTREAM_WHOAMI);
        if (upstream.isMissingNode()) {
            throw new br.gov.mt.pjc.apisixlab.shared.http.RecusadoException("APISIX", 404, "o upstream lab-whoami não existe", "/apisix/admin/upstreams/lab-whoami");
        }
        Map<String, Integer> pesos = new LinkedHashMap<>();
        upstream.path("nodes").properties().forEach(no -> pesos.put(no.getKey(), no.getValue().asInt()));
        JsonNode checks = upstream.path("checks");
        String chave = null;
        if ("chash".equals(JsonUtils.texto(upstream, "type"))) {
            chave = "header".equals(JsonUtils.texto(upstream, "hash_on")) ? "http_x_cliente" : "remote_addr";
        }
        return new BalanceamentoDto(upstream.path("type").asString("roundrobin"), chave, pesos,
                checks.has("active"), checks.has("passive"), nos());
    }

    /** Estado dos nós pela Control API; vazio quando o upstream não tem health check (o APISIX não cria o checker). */
    private List<NoSaudeDto> nos() {
        RespostaHttp resposta = control.exigir(Requisicao.get("/v1/healthcheck/upstreams/" + Lab.UPSTREAM_WHOAMI).aceitar(404));
        List<NoSaudeDto> nos = new ArrayList<>();
        for (JsonNode no : resposta.getJson().path("nodes").values()) {
            Map<String, Integer> contadores = new LinkedHashMap<>();
            no.path("counter").properties().forEach(c -> contadores.put(c.getKey(), c.getValue().asInt()));
            String nome = no.path("hostheader").asString(no.path("ip").asString()) + ":" + no.path("port").asInt();
            nos.add(new NoSaudeDto(nome, no.path("ip").asString(null), no.path("status").asString("?"), contadores));
        }
        return nos;
    }

    public BalanceamentoDto configurar(BalanceamentoRequestDto pedido) {
        if (pedido.pesoV1() + pedido.pesoV2() == 0) {
            throw new IllegalArgumentException("Pelo menos um nó precisa de peso maior que zero");
        }
        ObjectNode patch = json.createObjectNode();
        patch.put("type", pedido.tipo());
        ObjectNode nodes = patch.putObject("nodes");
        nodes.put(Lab.NO_V1, pedido.pesoV1());
        nodes.put(Lab.NO_V2, pedido.pesoV2());
        if ("chash".equals(pedido.tipo())) {
            // remote_addr é uma variável do NGINX (hash_on vars); um cabeçalho vai em hash_on header, pelo nome
            if ("http_x_cliente".equals(pedido.chave())) {
                patch.put("hash_on", "header");
                patch.put("key", "X-Cliente");
            } else {
                patch.put("hash_on", "vars");
                patch.put("key", "remote_addr");
            }
        } else {
            patch.putNull("hash_on");
            patch.putNull("key");
        }
        // O health check passivo só marca nós como doentes; quem os traz de volta é o ativo. Por isso o
        // APISIX exige o ativo junto: ligar só o passivo liga os dois.
        if (pedido.healthCheckAtivo() || pedido.healthCheckPassivo()) {
            ObjectNode checks = patch.putObject("checks");
            checks.set("active", checkAtivo());
            if (pedido.healthCheckPassivo()) {
                checks.set("passive", checkPassivo());
            }
        } else {
            patch.putNull("checks");
        }
        admin.alterar("upstreams", Lab.UPSTREAM_WHOAMI, patch);
        return estado();
    }

    /** GET /health a cada 1 s; 2 falhas HTTP, 1 de TCP ou 1 timeout tiram o nó; 1 sucesso o traz de volta. */
    private ObjectNode checkAtivo() {
        ObjectNode ativo = json.createObjectNode();
        ativo.put("type", "http");
        ativo.put("http_path", "/health");
        ativo.put("timeout", 1);
        ativo.putObject("healthy").put("interval", 1).put("successes", 1);
        ativo.putObject("unhealthy").put("interval", 1).put("http_failures", 2).put("tcp_failures", 1).put("timeouts", 1);
        return ativo;
    }

    /** Usa as respostas do tráfego real: 2 respostas 5xx ou 1 falha de conexão tiram o nó. */
    private ObjectNode checkPassivo() {
        ObjectNode passivo = json.createObjectNode();
        passivo.put("type", "http");
        passivo.putObject("healthy").put("successes", 3).putArray("http_statuses").add(200).add(201).add(204).add(302);
        ObjectNode doente = passivo.putObject("unhealthy");
        doente.put("http_failures", 2).put("tcp_failures", 1).put("timeouts", 1);
        doente.putArray("http_statuses").add(500).add(502).add(503).add(504);
        return passivo;
    }
}
