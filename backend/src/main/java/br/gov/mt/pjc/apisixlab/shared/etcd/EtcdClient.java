package br.gov.mt.pjc.apisixlab.shared.etcd;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChaveEtcdDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.RecusadoException;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Leitura do etcd pelo gateway HTTP/JSON da API v3 ({@code POST /v3/kv/range}). Chaves e valores trafegam
 * em base64; uma leitura por prefixo usa {@code range_end} = prefixo com o último byte + 1. Somente leitura:
 * quem escreve no etcd é o APISIX.
 */
@ApplicationScoped
public class EtcdClient extends ClienteHttp {

    @ConfigProperty(name = "etcd.url")
    String url;

    @Inject
    JsonMapper json;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_ETCD;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "anônimo (etcd sem auth)";
    }

    @Override
    protected String servico() {
        return "etcd";
    }

    @Override
    protected String cli(Requisicao requisicao) {
        return "docker exec -it apisix-lab-etcd etcdctl endpoint status";
    }

    /** Resultado de um range: a revisão do cluster e as chaves (com valor, se pedido). */
    public record Faixa(long revisao, List<ChaveEtcdDto> chaves) {
    }

    /** Todas as chaves sob o prefixo ({@code etcdctl get <prefixo> --prefix [--keys-only]}). */
    public Faixa porPrefixo(String prefixo, boolean soChaves) {
        ObjectNode corpo = json.createObjectNode()
                .put("key", base64(prefixo))
                .put("range_end", base64(fimDoPrefixo(prefixo)));
        if (soChaves) {
            corpo.put("keys_only", true);
        }
        JsonNode resposta = exigir(Requisicao.post("/v3/kv/range", corpo).cli(CliUtils.etcdctl(prefixo, true, soChaves))).getJson();
        return converter(resposta);
    }

    /** Uma chave ({@code etcdctl get <chave>}); 404 quando não existe. */
    public ChaveEtcdDto chave(String chave) {
        ObjectNode corpo = json.createObjectNode().put("key", base64(chave));
        JsonNode resposta = exigir(Requisicao.post("/v3/kv/range", corpo).cli(CliUtils.etcdctl(chave, false, false))).getJson();
        Faixa faixa = converter(resposta);
        if (faixa.chaves().isEmpty()) {
            throw new RecusadoException("etcd", 404, "a chave " + chave + " não existe", "/v3/kv/range");
        }
        return faixa.chaves().getFirst();
    }

    private Faixa converter(JsonNode resposta) {
        long revisao = resposta.path("header").path("revision").asLong(0);
        List<ChaveEtcdDto> chaves = new ArrayList<>();
        for (JsonNode kv : resposta.path("kvs").values()) {
            String valorTexto = kv.has("value") ? texto(kv.path("value").asString()) : null;
            chaves.add(new ChaveEtcdDto(texto(kv.path("key").asString()), valorJson(valorTexto),
                    kv.path("create_revision").asLong(0), kv.path("mod_revision").asLong(0), kv.path("version").asLong(0), revisao));
        }
        return new Faixa(revisao, chaves);
    }

    private Object valorJson(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            return json.readTree(texto);
        } catch (JacksonException e) {
            return texto;
        }
    }

    /** "/apisix/routes" → "/apisix/routet": o fim exclusivo de um range por prefixo. */
    public static String fimDoPrefixo(String prefixo) {
        byte[] bytes = prefixo.getBytes(StandardCharsets.UTF_8);
        for (int i = bytes.length - 1; i >= 0; i--) {
            if ((bytes[i] & 0xff) < 0xff) {
                bytes[i]++;
                return new String(bytes, 0, i + 1, StandardCharsets.ISO_8859_1);
            }
        }
        // Prefixo só com 0xff: o etcd usa "\0" para dizer "até o fim"
        return "\0";
    }

    public static String base64(String texto) {
        return Base64.getEncoder().encodeToString(texto.getBytes(StandardCharsets.ISO_8859_1.newEncoder().canEncode(texto)
                ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8));
    }

    private static String texto(String base64) {
        return new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
    }
}
