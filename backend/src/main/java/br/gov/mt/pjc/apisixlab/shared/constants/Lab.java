package br.gov.mt.pjc.apisixlab.shared.constants;

import java.util.List;

/**
 * Nomes de tudo o que o laboratório cria no APISIX, no Keycloak e no OPA, e os endereços que aparecem
 * na CLI equivalente. Centralizados aqui para que a preparação, os services e os testes usem exatamente
 * os mesmos identificadores.
 */
public final class Lab {

    private Lab() {
    }

    // Endereços do HOST (usados na CLI equivalente, para o aluno colar e repetir)
    public static final String GATEWAY_HOST = "http://localhost:39080";
    public static final String ADMIN_HOST = "http://localhost:39180";
    public static final String PROMETHEUS_HOST = "http://localhost:29091";
    public static final String KEYCLOAK_HOST = "http://localhost:38401";
    public static final String BACKEND_HOST = "http://localhost:28480";
    public static final String FRONTEND_HOST = "http://localhost:24600";

    /** A admin key vai para a CLI como variável de ambiente: o terminal não mostra o segredo. */
    public static final String VARIAVEL_ADMIN_KEY = "APISIX_ADMIN_KEY";
    public static final String CABECALHO_ADMIN_CLI = "X-API-KEY: $" + VARIAVEL_ADMIN_KEY;

    // Containers e rede (iguais ao docker-compose.yml)
    public static final String REDE = "apisix-lab_default";
    public static final String CONTAINER_APISIX = "apisix-lab-apisix";
    public static final String CONTAINER_ETCD = "apisix-lab-etcd";
    public static final String CONTAINER_VALKEY = "apisix-lab-valkey";
    public static final String CONTAINER_OPA = "apisix-lab-opa";
    public static final String CONTAINER_KEYCLOAK = "apisix-lab-keycloak";
    /**
     * As imagens do APISIX e do OPA não têm curl nem wget: para chamar o que só existe na rede interna
     * (Control API, OPA), a CLI equivalente usa um container descartável com curl na rede do compose.
     */
    public static final String CURL_INTERNO = "docker run --rm --network " + REDE + " curlimages/curl:8.17.0";
    public static final String CONTROL_INTERNO = "http://apisix:9090";
    public static final String OPA_INTERNO = "http://opa:8181";
    public static final String PROMETHEUS_INTERNO = "http://apisix:29091";

    // Upstreams, rotas e demais objetos do APISIX (ids fixos: o PUT com id é idempotente)
    public static final String UPSTREAM_WHOAMI = "lab-whoami";
    public static final String UPSTREAM_HTTPBIN = "lab-httpbin";
    public static final String UPSTREAM_V1 = "lab-whoami-v1";
    public static final String UPSTREAM_V2 = "lab-whoami-v2";
    public static final String UPSTREAM_RESILIENCIA = "lab-resiliencia";
    public static final String NO_V1 = "whoami-v1:80";
    public static final String NO_V2 = "whoami-v2:80";
    public static final String NO_HTTPBIN = "httpbin:8080";

    public static final String ROTA_WHOAMI = "lab-whoami";
    public static final String ROTA_HTTPBIN = "lab-httpbin";
    public static final String ROTA_PRODUTOS = "lab-produtos";
    public static final String ROTA_PLUGINS = "lab-plugins";
    public static final String ROTA_LIMITES = "lab-limites";
    public static final String ROTA_AUTH = "lab-auth";
    public static final String ROTA_OPA = "lab-opa";
    public static final String ROTA_CANARY = "lab-canary";
    public static final String ROTA_RESILIENCIA = "lab-resiliencia";

    public static final String GLOBAL_OBSERVABILIDADE = "lab-observabilidade";
    public static final String GLOBAL_PLUGINS = "lab-plugins-global";
    public static final String GLOBAL_LOGS = "lab-logs";
    public static final String PLUGIN_CONFIG_PADRAO = "lab-padrao";

    // Consumers e credenciais de estudo (APENAS PARA ESTUDO)
    public static final String CONSUMER_ANA = "lab-ana";
    public static final String CONSUMER_APP = "lab-app";
    public static final String CHAVE_ANA = "chave-da-ana";
    public static final String BASIC_USUARIO_ANA = "ana";
    public static final String BASIC_SENHA_ANA = "senha-ana-123";
    public static final String JWT_KEY_APP = "lab-app-chave";
    public static final String JWT_SEGREDO_APP = "segredo-hs256-do-lab-app-so-para-estudo";

    // Keycloak (realm recriado pelo preparar: o Keycloak roda em start-dev, sem volume)
    public static final String REALM = "lab";
    public static final String CLIENT_GATEWAY = "lab-gateway";
    public static final String SEGREDO_GATEWAY = "segredo-do-lab-gateway";
    public static final String CLIENT_ROPC = "teste-ropc";
    public static final String CLIENT_ROPC_CURTO = "teste-ropc-curto";
    public static final int VIDA_TOKEN_CURTO_SEGUNDOS = 5;

    // OPA
    public static final String POLITICA_OPA = "lab-gateway";
    public static final String PACOTE_OPA = "lab/gateway";

    // Prefixo dos objetos criados pelos testes
    public static final String PREFIXO_LAB = "lab-";
    public static final String PREFIXO_TESTE = "teste-";

    /** Personas dos roteiros (os mesmos nomes e senhas do keycloak-lab). */
    public static final List<Persona> PERSONAS = List.of(
            new Persona("ana", "Ana", "senha-ana-123", "gerente", "lê, cria e apaga pedidos"),
            new Persona("bruno", "Bruno", "senha-bruno-123", "vendedor", "lê e cria pedidos"),
            new Persona("carla", "Carla", "senha-carla-123", "cliente", "só lê"));

    public static Persona persona(String usuario) {
        return PERSONAS.stream().filter(p -> p.usuario().equals(usuario)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Persona desconhecida: " + usuario + " (use ana, bruno ou carla)"));
    }

    public static boolean doLab(String id) {
        return id != null && (id.startsWith(PREFIXO_LAB) || id.startsWith(PREFIXO_TESTE));
    }

    public record Persona(String usuario, String nome, String senha, String papel, String descricao) {
    }
}
