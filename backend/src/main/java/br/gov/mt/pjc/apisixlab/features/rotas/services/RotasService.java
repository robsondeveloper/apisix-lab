package br.gov.mt.pjc.apisixlab.features.rotas.services;

import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RecursosDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RotaGravadaDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RotaRequestDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RotaResumoDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.ServicoRequestDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.ServicoResumoDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.UpstreamResumoDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChaveEtcdDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.apisixlab.shared.etcd.EtcdClient;
import br.gov.mt.pjc.apisixlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Módulo 2: rota → serviço → upstream. Cada PUT vai para o etcd e vale no gateway em milissegundos, sem
 * reload; a mesma chave é lida logo depois direto do etcd para comparar.
 */
@ApplicationScoped
public class RotasService {

    @Inject
    AdminClient admin;

    @Inject
    EtcdClient etcd;

    @Inject
    JsonMapper json;

    public RecursosDto listar() {
        List<RotaResumoDto> rotas = admin.listar("routes").stream().map(RotasService::resumoRota)
                .sorted(Comparator.comparing(RotaResumoDto::id)).toList();
        List<UpstreamResumoDto> upstreams = admin.listar("upstreams").stream().map(RotasService::resumoUpstream)
                .sorted(Comparator.comparing(UpstreamResumoDto::id)).toList();
        List<ServicoResumoDto> servicos = admin.listar("services").stream()
                .map(s -> new ServicoResumoDto(s.path("id").asString(), JsonUtils.texto(s, "upstream_id"), JsonUtils.nomes(s.path("plugins"))))
                .sorted(Comparator.comparing(ServicoResumoDto::id)).toList();
        return new RecursosDto(rotas, upstreams, servicos);
    }

    public RotaGravadaDto gravar(String id, RotaRequestDto pedido) {
        boolean temUpstream = pedido.upstreamId() != null && !pedido.upstreamId().isBlank();
        boolean temServico = pedido.servicoId() != null && !pedido.servicoId().isBlank();
        if (temUpstream == temServico) {
            throw new IllegalArgumentException("Informe exatamente um: upstreamId (a rota aponta direto para os nós) ou servicoId (herda upstream e plugins do serviço)");
        }
        ObjectNode corpo = json.createObjectNode();
        corpo.put("name", id);
        corpo.put("desc", "criada pela tela Rotas do lab");
        corpo.put("uri", pedido.uri());
        if (pedido.metodos() != null && !pedido.metodos().isEmpty()) {
            ArrayNode metodos = corpo.putArray("methods");
            pedido.metodos().forEach(metodos::add);
        }
        if (pedido.host() != null && !pedido.host().isBlank()) {
            corpo.put("host", pedido.host());
        }
        if (temUpstream) {
            corpo.put("upstream_id", pedido.upstreamId());
        } else {
            corpo.put("service_id", pedido.servicoId());
        }
        JsonNode gravado = admin.gravar("routes", id, corpo);
        ChaveEtcdDto chave = etcd.chave("/apisix/routes/" + id);
        return new RotaGravadaDto(id, corpo, gravado, chave);
    }

    public RemocaoDto apagar(String id) {
        return new RemocaoDto(id, admin.apagar("routes", id));
    }

    public JsonNode gravarServico(String id, ServicoRequestDto pedido) {
        ObjectNode corpo = json.createObjectNode();
        corpo.put("name", id);
        corpo.put("desc", "criado pela tela Rotas do lab");
        corpo.put("upstream_id", pedido.upstreamId());
        if (pedido.prefixoRemovido() != null && !pedido.prefixoRemovido().isBlank()) {
            corpo.putObject("plugins").set("proxy-rewrite", ModeloRotas.reescrita(json, pedido.prefixoRemovido(), "/$1"));
        }
        return admin.gravar("services", id, corpo);
    }

    public RemocaoDto apagarServico(String id) {
        return new RemocaoDto(id, admin.apagar("services", id));
    }

    public static RotaResumoDto resumoRota(JsonNode rota) {
        String uri = JsonUtils.texto(rota, "uri");
        if (uri == null && rota.path("uris").isArray()) {
            uri = String.join(", ", JsonUtils.textos(rota, "uris"));
        }
        long atualizada = rota.path("update_time").asLong(0);
        return new RotaResumoDto(rota.path("id").asString(), uri, JsonUtils.textos(rota, "methods"), JsonUtils.texto(rota, "host"),
                JsonUtils.texto(rota, "upstream_id"), JsonUtils.texto(rota, "service_id"), JsonUtils.texto(rota, "plugin_config_id"),
                JsonUtils.nomes(rota.path("plugins")), atualizada == 0 ? null : Instant.ofEpochSecond(atualizada).toString());
    }

    public static UpstreamResumoDto resumoUpstream(JsonNode upstream) {
        Map<String, Integer> nos = new LinkedHashMap<>();
        JsonNode nodes = upstream.path("nodes");
        if (nodes.isObject()) {
            nodes.properties().forEach(no -> nos.put(no.getKey(), no.getValue().asInt()));
        } else if (nodes.isArray()) {
            nodes.values().forEach(no -> nos.put(no.path("host").asString() + ":" + no.path("port").asInt(), no.path("weight").asInt()));
        }
        return new UpstreamResumoDto(upstream.path("id").asString(), upstream.path("type").asString("roundrobin"), nos);
    }
}
