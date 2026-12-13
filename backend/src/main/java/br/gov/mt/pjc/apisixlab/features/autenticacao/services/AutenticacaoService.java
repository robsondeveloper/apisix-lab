package br.gov.mt.pjc.apisixlab.features.autenticacao.services;

import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.AutenticacaoRequestDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.ComparacaoDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.ConsumerResumoDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.EstadoAutenticacaoDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.MedicaoDto;
import br.gov.mt.pjc.apisixlab.features.gateway.services.GatewayService;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import br.gov.mt.pjc.apisixlab.shared.util.JsonUtils;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Módulo 6: a mesma rota (lab-auth, /auth/* → httpbin) protegida por key-auth, basic-auth, jwt-auth ou
 * openid-connect (Keycloak, bearer_only). O httpbin /headers mostra o que chega ao upstream.
 */
@ApplicationScoped
public class AutenticacaoService {

    private static final List<String> MODOS = List.of("key-auth", "basic-auth", "jwt-auth", "openid-connect");

    @Inject
    AdminClient admin;

    @Inject
    GatewayService gateway;

    @Inject
    TokensService tokens;

    @Inject
    JsonMapper json;

    /** O mesmo endereço que o backend usa para pedir tokens: o "iss" precisa bater. */
    @org.eclipse.microprofile.config.inject.ConfigProperty(name = "keycloak.url")
    String keycloakUrl;

    /** Rota inicial: key-auth escondendo a credencial do upstream. */
    public ObjectNode rotaPadrao() {
        return rota(new AutenticacaoRequestDto("key-auth", null, true));
    }

    /** Consumer lab-ana: key-auth (apikey) e basic-auth (ana / senha-ana-123). */
    public ObjectNode consumerAna() {
        ObjectNode consumer = json.createObjectNode();
        consumer.put("username", Lab.CONSUMER_ANA);
        consumer.put("desc", "pessoa: apikey e basic-auth (módulo 6)");
        ObjectNode plugins = consumer.putObject("plugins");
        plugins.putObject("key-auth").put("key", Lab.CHAVE_ANA);
        plugins.putObject("basic-auth").put("username", Lab.BASIC_USUARIO_ANA).put("password", Lab.BASIC_SENHA_ANA);
        return consumer;
    }

    /** Consumer lab-app: jwt-auth HS256 (key identifica o consumer, secret assina). */
    public ObjectNode consumerApp() {
        ObjectNode consumer = json.createObjectNode();
        consumer.put("username", Lab.CONSUMER_APP);
        consumer.put("desc", "aplicação: jwt-auth HS256 (módulo 6)");
        consumer.putObject("plugins").putObject("jwt-auth")
                .put("key", Lab.JWT_KEY_APP).put("secret", Lab.JWT_SEGREDO_APP).put("algorithm", "HS256");
        return consumer;
    }

    public EstadoAutenticacaoDto estado() {
        JsonNode rota = admin.ler("routes", Lab.ROTA_AUTH);
        JsonNode plugins = rota.path("plugins");
        String modo = MODOS.stream().filter(plugins::has).findFirst().orElse("nenhum");
        String validacao = null;
        boolean esconder = false;
        if ("openid-connect".equals(modo)) {
            validacao = plugins.path(modo).path("use_jwks").asBoolean(false) ? "jwks" : "introspeccao";
        } else if (!"nenhum".equals(modo)) {
            esconder = plugins.path(modo).path("hide_credentials").asBoolean(false);
        }
        List<ConsumerResumoDto> consumers = admin.listar("consumers").stream()
                .map(c -> new ConsumerResumoDto(c.path("username").asString(), JsonUtils.nomes(c.path("plugins"))))
                .sorted(Comparator.comparing(ConsumerResumoDto::username)).toList();
        // O openid-connect guarda o client_secret do lab-gateway na rota: mascarado, como em toda resposta
        return new EstadoAutenticacaoDto(modo, validacao, esconder, MascaraUtils.mascarar(plugins), consumers);
    }

    public EstadoAutenticacaoDto configurar(AutenticacaoRequestDto pedido) {
        admin.gravar("routes", Lab.ROTA_AUTH, rota(pedido));
        return estado();
    }

    private ObjectNode rota(AutenticacaoRequestDto pedido) {
        ObjectNode rota = ModeloRotas.rota(json, Lab.ROTA_AUTH, "/auth/*", Lab.UPSTREAM_HTTPBIN, "/auth",
                "módulo 6: autenticação (/auth/headers → httpbin /headers)");
        ObjectNode plugins = (ObjectNode) rota.get("plugins");
        switch (pedido.modo()) {
            case "key-auth", "basic-auth", "jwt-auth" -> plugins.putObject(pedido.modo()).put("hide_credentials", pedido.esconderCredencial());
            case "openid-connect" -> plugins.set("openid-connect", oidc(!"introspeccao".equals(pedido.validacao())));
            default -> {
            }
        }
        return rota;
    }

    /**
     * openid-connect só como validador de bearer token (bearer_only: sem redirecionar para login). Com use_jwks
     * a assinatura é conferida localmente com as chaves públicas do Keycloak (JWKS, em cache); sem ele, cada
     * requisição pergunta ao Keycloak (introspecção RFC 7662) usando o client confidencial lab-gateway.
     */
    public ObjectNode oidc(boolean jwks) {
        ObjectNode config = json.createObjectNode();
        config.put("client_id", Lab.CLIENT_GATEWAY);
        config.put("client_secret", Lab.SEGREDO_GATEWAY);
        config.put("discovery", keycloakUrl + "/realms/" + Lab.REALM + "/.well-known/openid-configuration");
        config.put("bearer_only", true);
        config.put("realm", Lab.REALM);
        config.put("use_jwks", jwks);
        config.put("token_signing_alg_values_expected", "RS256");
        // Nada de tolerância de relógio: o lab quer ver o token recusado logo que vence
        config.put("iat_slack", 0);
        config.put("access_token_expires_leeway", 0);
        config.put("set_access_token_header", false);
        config.put("set_userinfo_header", true);
        return config;
    }

    /** 10 requisições validando por JWKS e 10 por introspecção; restaura a rota no fim. */
    /** Rodadas por modo: cada uma com um token novo, medindo a primeira requisição e as seguintes. */
    static final int RODADAS = 5;
    static final int SEGUINTES = 3;

    public ComparacaoDto comparar(String usuario) {
        JsonNode anterior = admin.ler("routes", Lab.ROTA_AUTH);
        try {
            MedicaoDto jwks = medir(true, usuario);
            MedicaoDto introspeccao = medir(false, usuario);
            return new ComparacaoDto(jwks, introspeccao);
        } finally {
            ObjectNode restaurada = (ObjectNode) anterior.deepCopy();
            restaurada.remove(List.of("id", "create_time", "update_time"));
            admin.gravar("routes", Lab.ROTA_AUTH, restaurada);
        }
    }

    private MedicaoDto medir(boolean jwks, String usuario) {
        admin.gravar("routes", Lab.ROTA_AUTH, rota(new AutenticacaoRequestDto("openid-connect", jwks ? "jwks" : "introspeccao", false)));
        // A mudança chega aos workers pelo watch do etcd em milissegundos; a requisição de aquecimento
        // (discovery e JWKS em cache) usa um token próprio e fica fora das medidas.
        esperarConfiguracao(Map.of("Authorization", "Bearer " + tokens.keycloak(usuario, false).token()));
        // O openid-connect guarda em cache o resultado da introspecção até o exp do token
        // (introspection_interval 0): só a primeira requisição de cada token vai ao Keycloak.
        List<Double> primeiras = new ArrayList<>();
        List<Double> seguintes = new ArrayList<>();
        Map<String, Integer> status = new TreeMap<>();
        for (int r = 0; r < RODADAS; r++) {
            Map<String, String> cabecalhos = Map.of("Authorization", "Bearer " + tokens.keycloak(usuario, false).token());
            for (int i = 0; i <= SEGUINTES; i++) {
                RespostaGatewayDto resposta = gateway.enviar("GET", "/auth/headers", cabecalhos, null);
                (i == 0 ? primeiras : seguintes).add(resposta.duracaoMs());
                status.merge(String.valueOf(resposta.status()), 1, Integer::sum);
            }
        }
        return new MedicaoDto(media(primeiras), media(seguintes), status);
    }

    static double media(List<Double> valores) {
        double media = valores.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return Math.round(media * 10) / 10.0;
    }

    private void esperarConfiguracao(Map<String, String> cabecalhos) {
        for (int i = 0; i < 5; i++) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (gateway.enviar("GET", "/auth/headers", cabecalhos, null).status() == 200) {
                return;
            }
        }
    }
}
