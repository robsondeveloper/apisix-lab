package br.gov.mt.pjc.apisixlab.features.sistema.services;

import br.gov.mt.pjc.apisixlab.features.autenticacao.services.AutenticacaoService;
import br.gov.mt.pjc.apisixlab.features.canary.services.CanaryService;
import br.gov.mt.pjc.apisixlab.features.limites.services.LimitesService;
import br.gov.mt.pjc.apisixlab.features.metricas.services.MetricasService;
import br.gov.mt.pjc.apisixlab.features.opa.services.OpaGatewayService;
import br.gov.mt.pjc.apisixlab.features.plugins.services.PluginsService;
import br.gov.mt.pjc.apisixlab.features.receptor.services.ReceptorService;
import br.gov.mt.pjc.apisixlab.features.resiliencia.services.ResilienciaService;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.PassoPreparacaoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.enums.SituacaoPassoEnum;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ModeloRotas;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.keycloak.KeycloakClient;
import br.gov.mt.pjc.apisixlab.shared.opa.OpaClient;
import br.gov.mt.pjc.apisixlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Cria, de forma idempotente, tudo o que o lab usa: no APISIX (upstreams, rotas, global rule, plugin config,
 * consumers), no Keycloak (realm lab, papéis, clients e personas) e no OPA (política lab-gateway). Objetos
 * que as telas editam só são criados quando faltam; os fixos são comparados e corrigidos.
 * Rodar duas vezes seguidas: tudo JA_EXISTIA.
 */
@ApplicationScoped
public class PreparacaoService {

    /** Ordem de remoção no recriar: quem referencia vem antes de quem é referenciado. */
    private static final List<String> TIPOS_REMOCAO = List.of("routes", "services", "plugin_configs", "global_rules", "consumers",
            "consumer_groups", "upstreams");

    @Inject
    AdminClient admin;

    @Inject
    KeycloakClient keycloak;

    @Inject
    OpaClient opa;

    @Inject
    ReceptorService receptor;

    @Inject
    PluginsService plugins;

    @Inject
    LimitesService limites;

    @Inject
    AutenticacaoService autenticacao;

    @Inject
    OpaGatewayService opaGateway;

    @Inject
    CanaryService canary;

    @Inject
    ResilienciaService resiliencia;

    @Inject
    MetricasService metricas;

    @Inject
    JsonMapper json;

    public synchronized PreparacaoDto preparar() {
        List<PassoPreparacaoDto> passos = new ArrayList<>();
        prepararApisix(passos);
        prepararKeycloak(passos);
        prepararOpa(passos);
        return new PreparacaoDto(passos);
    }

    /** Apaga só o que é do lab (ids lab-* e teste-*, realm lab, política lab-gateway) e prepara de novo. */
    public synchronized PreparacaoDto recriar() {
        for (String tipo : TIPOS_REMOCAO) {
            for (JsonNode objeto : admin.listar(tipo)) {
                String id = "consumers".equals(tipo) ? objeto.path("username").asString() : objeto.path("id").asString();
                if (Lab.doLab(id)) {
                    admin.apagar(tipo, id);
                }
            }
        }
        keycloak.admin(Requisicao.delete("/admin/realms/" + Lab.REALM).aceitar(404));
        JsonNode politicas = opa.exigir(Requisicao.get("/v1/policies")).getJson().path("result");
        for (JsonNode politica : politicas.values()) {
            String id = politica.path("id").asString();
            if (Lab.doLab(id)) {
                opa.exigir(Requisicao.delete("/v1/policies/" + id).aceitar(404));
            }
        }
        receptor.limpar();
        return preparar();
    }

    // ------------------------------------------------------------------ APISIX

    private void prepararApisix(List<PassoPreparacaoDto> passos) {
        // Upstreams
        garantir(passos, "upstreams", Lab.UPSTREAM_WHOAMI, "Upstream lab-whoami (whoami-v1:80 e whoami-v2:80, roundrobin)",
                upstreamWhoami(), true);
        garantir(passos, "upstreams", Lab.UPSTREAM_HTTPBIN, "Upstream lab-httpbin (httpbin:8080)",
                ModeloRotas.upstream(json, Lab.UPSTREAM_HTTPBIN, "go-httpbin: eco, atrasos e status sob demanda", Lab.NO_HTTPBIN), false);
        garantir(passos, "upstreams", Lab.UPSTREAM_V1, "Upstream lab-whoami-v1 (só a v1)",
                ModeloRotas.upstream(json, Lab.UPSTREAM_V1, "só a v1 (módulos 5 e 8)", Lab.NO_V1), false);
        garantir(passos, "upstreams", Lab.UPSTREAM_V2, "Upstream lab-whoami-v2 (só a v2)",
                ModeloRotas.upstream(json, Lab.UPSTREAM_V2, "só a v2 (módulo 8)", Lab.NO_V2), false);
        garantir(passos, "upstreams", Lab.UPSTREAM_RESILIENCIA, "Upstream lab-resiliencia (httpbin, sem retries)",
                resiliencia.upstream(ResilienciaService.PADRAO.retries()), true);
        // Global rule e plugin config
        garantir(passos, "global_rules", Lab.GLOBAL_OBSERVABILIDADE, "Global rule lab-observabilidade (prometheus + request-id)",
                metricas.globalObservabilidade(), false);
        garantir(passos, "plugin_configs", Lab.PLUGIN_CONFIG_PADRAO, "Plugin config lab-padrao (response-rewrite + cors)",
                plugins.pluginConfigPadrao(), false);
        // Consumers (as credenciais voltam cifradas: a comparação aceita qualquer $ENC$)
        garantir(passos, "consumers", Lab.CONSUMER_ANA, "Consumer lab-ana (key-auth chave-da-ana + basic-auth ana)",
                autenticacao.consumerAna(), false);
        garantir(passos, "consumers", Lab.CONSUMER_APP, "Consumer lab-app (jwt-auth HS256, key lab-app-chave)",
                autenticacao.consumerApp(), false);
        // Rotas
        garantir(passos, "routes", Lab.ROTA_WHOAMI, "Rota lab-whoami (/whoami/* → upstream lab-whoami)",
                ModeloRotas.rota(json, Lab.ROTA_WHOAMI, "/whoami/*", Lab.UPSTREAM_WHOAMI, "/whoami",
                        "módulos 1 e 3: /whoami/ → whoami v1 e v2"), false);
        garantir(passos, "routes", Lab.ROTA_HTTPBIN, "Rota lab-httpbin (/httpbin/* → upstream lab-httpbin)",
                ModeloRotas.rota(json, Lab.ROTA_HTTPBIN, "/httpbin/*", Lab.UPSTREAM_HTTPBIN, "/httpbin",
                        "módulo 1: /httpbin/get → httpbin /get"), false);
        garantir(passos, "routes", Lab.ROTA_PLUGINS, "Rota lab-plugins (/plugins/* → httpbin)", plugins.rotaPadrao(), true);
        garantir(passos, "routes", Lab.ROTA_LIMITES, "Rota lab-limites (/limites/* → whoami-v1, limit-count 5/min)", limites.rotaPadrao(), true);
        garantir(passos, "routes", Lab.ROTA_AUTH, "Rota lab-auth (/auth/* → httpbin, key-auth)", autenticacao.rotaPadrao(), true);
        garantir(passos, "routes", Lab.ROTA_OPA, "Rota lab-opa (/opa/* → httpbin, openid-connect + opa)", opaGateway.rotaPadrao(), true);
        garantir(passos, "routes", Lab.ROTA_CANARY, "Rota lab-canary (/canary/* → 90% v1, 10% v2)", canary.rotaPadrao(), true);
        garantir(passos, "routes", Lab.ROTA_RESILIENCIA, "Rota lab-resiliencia (/resiliencia/* → httpbin, timeout 1 s + api-breaker)",
                resiliencia.rotaPadrao(), true);
    }

    /**
     * PUT com id fixo só quando falta (CRIADO) ou, para objetos fixos, quando o que está lá não contém o
     * desejado (ATUALIZADO). Objetos editáveis pelas telas nunca são sobrescritos por aqui.
     */
    private void garantir(List<PassoPreparacaoDto> passos, String tipo, String id, String descricao, ObjectNode desejado, boolean editavel) {
        JsonNode atual = admin.ler(tipo, id);
        SituacaoPassoEnum situacao;
        if (atual.isMissingNode()) {
            situacao = SituacaoPassoEnum.CRIADO;
        } else if (editavel || JsonUtils.contem(atual, desejado)) {
            situacao = SituacaoPassoEnum.JA_EXISTIA;
        } else {
            situacao = SituacaoPassoEnum.ATUALIZADO;
        }
        if (situacao != SituacaoPassoEnum.JA_EXISTIA) {
            admin.gravar(tipo, id, desejado);
        }
        passos.add(new PassoPreparacaoDto(descricao, situacao.name()));
    }

    // ------------------------------------------------------------------ Keycloak

    private void prepararKeycloak(List<PassoPreparacaoDto> passos) {
        String realm = "/admin/realms/" + Lab.REALM;
        RespostaHttp atual = keycloak.admin(Requisicao.get(realm).aceitar(404));
        if (atual.getStatus() == 404) {
            ObjectNode novo = json.createObjectNode();
            novo.put("realm", Lab.REALM);
            novo.put("enabled", true);
            novo.put("displayName", "APISIX Lab");
            // HTTP puro no lab (start-dev): sem exigir TLS nem de fora da rede local
            novo.put("sslRequired", "none");
            novo.put("accessTokenLifespan", 300);
            keycloak.admin(Requisicao.post("/admin/realms", novo));
            passos.add(new PassoPreparacaoDto("Realm lab no Keycloak (sslRequired none)", SituacaoPassoEnum.CRIADO.name()));
        } else {
            passos.add(new PassoPreparacaoDto("Realm lab no Keycloak (sslRequired none)", SituacaoPassoEnum.JA_EXISTIA.name()));
        }
        for (Lab.Persona persona : Lab.PERSONAS) {
            RespostaHttp papel = keycloak.admin(Requisicao.get(realm + "/roles/" + persona.papel()).aceitar(404));
            boolean criar = papel.getStatus() == 404;
            if (criar) {
                ObjectNode novo = json.createObjectNode();
                novo.put("name", persona.papel());
                novo.put("description", persona.descricao());
                keycloak.admin(Requisicao.post(realm + "/roles", novo));
            }
            passos.add(new PassoPreparacaoDto("Papel " + persona.papel() + " no realm lab", situacao(criar)));
        }
        garantirClient(passos, Lab.CLIENT_GATEWAY, "Client lab-gateway (confidencial: o APISIX o usa na introspecção)", clientGateway());
        garantirClient(passos, Lab.CLIENT_ROPC, "Client teste-ropc (público, grant password, só para o lab)", clientRopc(Lab.CLIENT_ROPC, null));
        garantirClient(passos, Lab.CLIENT_ROPC_CURTO, "Client teste-ropc-curto (tokens de " + Lab.VIDA_TOKEN_CURTO_SEGUNDOS + " s)",
                clientRopc(Lab.CLIENT_ROPC_CURTO, Lab.VIDA_TOKEN_CURTO_SEGUNDOS));
        for (Lab.Persona persona : Lab.PERSONAS) {
            garantirUsuario(passos, persona);
        }
    }

    private ObjectNode clientGateway() {
        ObjectNode client = json.createObjectNode();
        client.put("clientId", Lab.CLIENT_GATEWAY);
        client.put("name", "APISIX (openid-connect)");
        client.put("enabled", true);
        client.put("publicClient", false);
        client.put("clientAuthenticatorType", "client-secret");
        client.put("secret", Lab.SEGREDO_GATEWAY);
        client.put("standardFlowEnabled", false);
        client.put("directAccessGrantsEnabled", false);
        client.put("serviceAccountsEnabled", false);
        return client;
    }

    private ObjectNode clientRopc(String id, Integer vidaSegundos) {
        ObjectNode client = json.createObjectNode();
        client.put("clientId", id);
        client.put("name", "Grant password para os testes do lab");
        client.put("enabled", true);
        client.put("publicClient", true);
        client.put("standardFlowEnabled", false);
        client.put("directAccessGrantsEnabled", true);
        if (vidaSegundos != null) {
            client.putObject("attributes").put("access.token.lifespan", String.valueOf(vidaSegundos));
        }
        // Armadilha do Keycloak 26: a introspecção só aceita o client que pergunta se ele estiver no "aud" do
        // token ("Client 'lab-gateway' is not in the token audience" → active:false → 401 no APISIX)
        ObjectNode audiencia = client.putArray("protocolMappers").addObject();
        audiencia.put("name", "audiencia-lab-gateway");
        audiencia.put("protocol", "openid-connect");
        audiencia.put("protocolMapper", "oidc-audience-mapper");
        audiencia.putObject("config").put("included.client.audience", Lab.CLIENT_GATEWAY).put("access.token.claim", "true")
                .put("id.token.claim", "false").put("introspection.token.claim", "true");
        return client;
    }

    private void garantirClient(List<PassoPreparacaoDto> passos, String clientId, String descricao, ObjectNode desejado) {
        String base = "/admin/realms/" + Lab.REALM + "/clients";
        JsonNode lista = keycloak.admin(Requisicao.get(base + "?clientId=" + clientId)).getJson();
        boolean criar = lista.isEmpty();
        if (criar) {
            keycloak.admin(Requisicao.post(base, desejado));
        }
        passos.add(new PassoPreparacaoDto(descricao, situacao(criar)));
    }

    private void garantirUsuario(List<PassoPreparacaoDto> passos, Lab.Persona persona) {
        String base = "/admin/realms/" + Lab.REALM + "/users";
        JsonNode lista = keycloak.admin(Requisicao.get(base + "?username=" + persona.usuario() + "&exact=true")).getJson();
        boolean criar = lista.isEmpty();
        if (criar) {
            ObjectNode usuario = json.createObjectNode();
            usuario.put("username", persona.usuario());
            usuario.put("enabled", true);
            // O perfil do Keycloak 26 exige nome, sobrenome e e-mail; sem eles o grant password devolve
            // "Account is not fully set up"
            usuario.put("firstName", persona.nome());
            usuario.put("lastName", "Lab");
            usuario.put("email", persona.usuario() + "@lab.local");
            usuario.put("emailVerified", true);
            ArrayNode credenciais = usuario.putArray("credentials");
            credenciais.addObject().put("type", "password").put("value", persona.senha()).put("temporary", false);
            keycloak.admin(Requisicao.post(base, usuario));
            lista = keycloak.admin(Requisicao.get(base + "?username=" + persona.usuario() + "&exact=true")).getJson();
        }
        String id = lista.path(0).path("id").asString();
        String mapeamentos = base + "/" + id + "/role-mappings/realm";
        JsonNode atuais = keycloak.admin(Requisicao.get(mapeamentos)).getJson();
        boolean temPapel = false;
        for (JsonNode papel : atuais.values()) {
            temPapel |= persona.papel().equals(papel.path("name").asString());
        }
        if (!temPapel) {
            JsonNode papel = keycloak.admin(Requisicao.get("/admin/realms/" + Lab.REALM + "/roles/" + persona.papel())).getJson();
            ArrayNode corpo = json.createArrayNode();
            corpo.add(papel);
            keycloak.admin(Requisicao.de("POST", mapeamentos).corpo(corpo));
        }
        SituacaoPassoEnum situacao = criar ? SituacaoPassoEnum.CRIADO : temPapel ? SituacaoPassoEnum.JA_EXISTIA : SituacaoPassoEnum.ATUALIZADO;
        passos.add(new PassoPreparacaoDto("Usuário " + persona.usuario() + " (papel " + persona.papel() + ")", situacao.name()));
    }

    // ------------------------------------------------------------------ OPA

    private void prepararOpa(List<PassoPreparacaoDto> passos) {
        boolean criar = opaGateway.politicaCarregada() == null;
        if (criar) {
            opa.exigir(Requisicao.putTexto(OpaGatewayService.CAMINHO_POLITICA, opaGateway.politicaOriginal()));
        }
        passos.add(new PassoPreparacaoDto("Política lab-gateway no OPA (pacote lab.gateway)", situacao(criar)));
    }

    private static String situacao(boolean criado) {
        return (criado ? SituacaoPassoEnum.CRIADO : SituacaoPassoEnum.JA_EXISTIA).name();
    }


    /**
     * Upstream dos módulos 1 a 3. Timeout de conexão curto (o padrão do APISIX é 60 s): com um nó fora do ar
     * e sem health check, a requisição presa no IP antigo desiste em 2 s e o APISIX tenta o outro nó (retry).
     */
    private ObjectNode upstreamWhoami() {
        ObjectNode upstream = ModeloRotas.upstream(json, Lab.UPSTREAM_WHOAMI, "whoami v1 e v2 (módulos 1 a 3)", Lab.NO_V1, Lab.NO_V2);
        upstream.putObject("timeout").put("connect", 2).put("send", 5).put("read", 5);
        return upstream;
    }
}
