package br.gov.mt.pjc.apisixlab.features.limites.services;

import br.gov.mt.pjc.apisixlab.features.limites.dtos.ChaveValkeyDto;
import br.gov.mt.pjc.apisixlab.features.limites.dtos.EstadoLimitesDto;
import br.gov.mt.pjc.apisixlab.features.limites.dtos.LimitesRequestDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import br.gov.mt.pjc.apisixlab.shared.valkey.ValkeyInstrumentado;
import io.vertx.redis.client.Response;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Módulo 5: limit-count (janela fixa; local = um contador por instância do APISIX, redis = um contador para
 * o cluster inteiro no Valkey), limit-req (leaky bucket: taxa + burst que espera) e limit-conn (conexões
 * simultâneas), na rota lab-limites (/limites/* → whoami-v1).
 */
@ApplicationScoped
public class LimitesService {

    public static final String PADRAO_CHAVES = "plugin-limit-*";
    private static final List<String> PLUGINS = List.of("limit-count", "limit-req", "limit-conn");

    @Inject
    AdminClient admin;

    @Inject
    ValkeyInstrumentado valkey;

    @Inject
    JsonMapper json;

    /** Rota inicial: limit-count local, 5 requisições por minuto por IP. */
    public ObjectNode rotaPadrao() {
        return rota(new LimitesRequestDto("limit-count", "local", 5, 60, null, null, null));
    }

    public EstadoLimitesDto estado() {
        JsonNode plugins = admin.ler("routes", Lab.ROTA_LIMITES).path("plugins");
        for (String plugin : PLUGINS) {
            if (plugins.has(plugin)) {
                return new EstadoLimitesDto(plugin, plugins.get(plugin));
            }
        }
        return new EstadoLimitesDto(null, null);
    }

    public EstadoLimitesDto configurar(LimitesRequestDto pedido) {
        admin.gravar("routes", Lab.ROTA_LIMITES, rota(pedido));
        return estado();
    }

    private ObjectNode rota(LimitesRequestDto pedido) {
        ObjectNode rota = ModeloRotas.rota(json, Lab.ROTA_LIMITES, "/limites/*", Lab.UPSTREAM_V1, null,
                "módulo 5: rate limiting (/limites/ → whoami-v1)");
        ObjectNode plugins = (ObjectNode) rota.get("plugins");
        ObjectNode config = plugins.putObject(pedido.plugin());
        // Quem é "o cliente" que está sendo limitado: o IP de origem (o backend, quando a tela dispara)
        config.put("key_type", "var");
        config.put("key", "remote_addr");
        config.put("rejected_code", 429);
        switch (pedido.plugin()) {
            case "limit-count" -> {
                config.put("count", valor(pedido.quantidade(), 5));
                config.put("time_window", valor(pedido.janelaSegundos(), 60));
                config.put("show_limit_quota_header", true);
                String politica = pedido.politica() == null ? "local" : pedido.politica();
                config.put("policy", politica);
                if ("redis".equals(politica)) {
                    config.put("redis_host", "valkey");
                    config.put("redis_port", 6379);
                    config.put("redis_timeout", 1000);
                }
            }
            case "limit-req" -> {
                config.put("rate", valor(pedido.taxa(), 1));
                config.put("burst", valor(pedido.burst(), 3));
                // nodelay false: o excedente dentro do burst ESPERA a vez (leaky bucket) em vez de ser recusado
                config.put("nodelay", false);
            }
            default -> {
                config.put("conn", valor(pedido.conexoes(), 2));
                config.put("burst", 0);
                config.put("default_conn_delay", 0.1);
            }
        }
        return rota;
    }

    /** SCAN + TYPE + GET/HGETALL + TTL das chaves de limite no Valkey. */
    public List<ChaveValkeyDto> chavesValkey() {
        List<String> chaves = new ArrayList<>();
        String cursor = "0";
        do {
            Response resposta = valkey.executar(CliUtils.valkeyCli("--scan", "--pattern", PADRAO_CHAVES),
                    "SCAN", cursor, "MATCH", PADRAO_CHAVES, "COUNT", "100");
            cursor = resposta.get(0).toString();
            for (Response chave : resposta.get(1)) {
                chaves.add(chave.toString());
            }
        } while (!"0".equals(cursor) && chaves.size() < 100);
        List<ChaveValkeyDto> lista = new ArrayList<>();
        for (String chave : chaves) {
            String tipo = valkey.executar(CliUtils.valkeyCli("TYPE", chave), "TYPE", chave).toString();
            String valor = switch (tipo) {
                case "string" -> texto(valkey.executar(CliUtils.valkeyCli("GET", chave), "GET", chave));
                case "hash" -> texto(valkey.executar(CliUtils.valkeyCli("HGETALL", chave), "HGETALL", chave));
                default -> "(" + tipo + ")";
            };
            long ttl = valkey.executar(CliUtils.valkeyCli("TTL", chave), "TTL", chave).toLong();
            lista.add(new ChaveValkeyDto(chave, tipo, valor, ttl));
        }
        return lista;
    }

    private static String texto(Response resposta) {
        return resposta == null ? null : resposta.toString();
    }

    private static int valor(Integer valor, int padrao) {
        return valor == null ? padrao : valor;
    }
}
