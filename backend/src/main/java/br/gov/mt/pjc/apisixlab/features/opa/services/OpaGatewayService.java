package br.gov.mt.pjc.apisixlab.features.opa.services;

import br.gov.mt.pjc.apisixlab.features.autenticacao.services.AutenticacaoService;
import br.gov.mt.pjc.apisixlab.features.autenticacao.services.TokensService;
import br.gov.mt.pjc.apisixlab.features.gateway.services.GatewayService;
import br.gov.mt.pjc.apisixlab.features.opa.dtos.EstadoOpaDto;
import br.gov.mt.pjc.apisixlab.features.opa.dtos.TesteOpaDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.opa.OpaClient;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import br.gov.mt.pjc.apisixlab.shared.util.RecursosUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Módulo 7: o gateway aplica (plugin opa), o OPA decide (política lab-gateway). A rota lab-opa valida o token
 * do Keycloak com openid-connect e, em seguida, pergunta ao OPA com o JWT no input.
 */
@ApplicationScoped
public class OpaGatewayService {

    public static final String CAMINHO_POLITICA = "/v1/policies/" + Lab.POLITICA_OPA;

    @Inject
    OpaClient opa;

    @Inject
    AdminClient admin;

    @Inject
    GatewayService gateway;

    @Inject
    TokensService tokens;

    @Inject
    AutenticacaoService autenticacao;

    @Inject
    JsonMapper json;

    public String politicaOriginal() {
        return RecursosUtils.texto("opa/lab-gateway.rego");
    }

    /** /opa/pedidos/1 → httpbin /anything/pedidos/1, com openid-connect (JWKS) + opa. */
    public ObjectNode rotaPadrao() {
        ObjectNode rota = ModeloRotas.rota(json, Lab.ROTA_OPA, "/opa/*", Lab.UPSTREAM_HTTPBIN, null,
                "módulo 7: autorização com OPA (/opa/pedidos/1 → httpbin /anything/pedidos/1)");
        ObjectNode plugins = (ObjectNode) rota.get("plugins");
        plugins.set("proxy-rewrite", ModeloRotas.reescrita(json, "/opa", "/anything/$1"));
        plugins.set("openid-connect", autenticacao.oidc(true));
        ObjectNode configOpa = plugins.putObject("opa");
        configOpa.put("host", Lab.OPA_INTERNO);
        configOpa.put("policy", Lab.PACOTE_OPA);
        configOpa.put("with_route", true);
        configOpa.putArray("send_headers_upstream").add("X-Usuario").add("X-Papeis");
        return rota;
    }

    /** Texto da política carregada, ou null quando não existe. */
    public String politicaCarregada() {
        RespostaHttp resposta = opa.exigir(Requisicao.get(CAMINHO_POLITICA).aceitar(404));
        return resposta.getStatus() == 404 ? null : resposta.getJson().path("result").path("raw").asString(null);
    }

    /** Checagem silenciosa da saúde: o OPA guarda as políticas só em memória e as perde ao ser recriado. */
    public boolean politicaPresente() {
        return opa.exigir(Requisicao.get(CAMINHO_POLITICA).silenciosa().aceitar(404)).getStatus() == 200;
    }

    public EstadoOpaDto estado() {
        return new EstadoOpaDto(politicaCarregada(), MascaraUtils.mascarar(admin.ler("routes", Lab.ROTA_OPA).path("plugins")));
    }

    public EstadoOpaDto gravar(String rego) {
        opa.exigir(Requisicao.putTexto(CAMINHO_POLITICA, rego));
        return estado();
    }

    public TesteOpaDto testar(String usuario, String metodo, String caminho) {
        String token = tokens.keycloak(usuario, false).token();
        ObjectNode input = input(metodo, caminho, "Bearer " + token);
        ObjectNode corpo = json.createObjectNode();
        corpo.set("input", input);
        JsonNode resultado = opa.exigir(Requisicao.post("/v1/data/" + Lab.PACOTE_OPA, corpo)).getJson().path("result");
        // O plugin opa lê só estes campos; o resto do pacote (token, claims...) fica de fora
        ObjectNode decisao = json.createObjectNode();
        for (String campo : List.of("allow", "reason", "status_code", "headers")) {
            if (resultado.has(campo)) {
                decisao.set(campo, resultado.get(campo));
            }
        }
        RespostaGatewayDto resposta = gateway.enviar(metodo, caminho, Map.of("Authorization", "Bearer " + token), null);
        return new TesteOpaDto(MascaraUtils.mascarar(input), decisao, resposta);
    }

    /** O input no formato que o plugin opa do APISIX 3.21 envia (type, request, var), sem a rota inteira. */
    private ObjectNode input(String metodo, String caminho, String autorizacao) {
        ObjectNode input = json.createObjectNode();
        input.put("type", "http");
        ObjectNode requisicao = input.putObject("request");
        requisicao.put("scheme", "http");
        requisicao.put("method", metodo);
        requisicao.put("path", caminho);
        requisicao.put("host", "apisix");
        requisicao.put("port", 39080);
        requisicao.putObject("query");
        ObjectNode cabecalhos = requisicao.putObject("headers");
        cabecalhos.put("authorization", autorizacao);
        cabecalhos.put("host", "apisix:39080");
        ObjectNode variaveis = input.putObject("var");
        variaveis.put("timestamp", Instant.now().getEpochSecond());
        variaveis.put("server_port", "39080");
        input.putObject("route").put("id", Lab.ROTA_OPA).put("uri", "/opa/*");
        return input;
    }
}
