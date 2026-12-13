package br.gov.mt.pjc.apisixlab.shared.keycloak;

import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Keycloak (coadjuvante, start-dev): token endpoint e Admin API REST. O token de admin (realm master,
 * client admin-cli) fica em cache até perto de vencer. A CLI da Admin API usa {@code $KC_ADMIN_TOKEN}.
 */
@ApplicationScoped
public class KeycloakClient extends ClienteHttp {

    @ConfigProperty(name = "keycloak.url")
    String url;

    @ConfigProperty(name = "keycloak.admin-usuario")
    String adminUsuario;

    @ConfigProperty(name = "keycloak.admin-senha")
    String adminSenha;

    private volatile String tokenAdmin;
    private volatile long venceEm;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_KEYCLOAK;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "admin (realm master, admin-cli)";
    }

    @Override
    protected String servico() {
        return "Keycloak";
    }

    @Override
    protected String cli(Requisicao requisicao) {
        return CliUtils.curl(requisicao.getMetodo(), Lab.KEYCLOAK_HOST + requisicao.getCaminho(),
                List.of("Authorization: Bearer $KC_ADMIN_TOKEN"), requisicao.getCorpo());
    }

    /** Chamada à Admin API ({@code /admin/realms/...}) com o token de admin. */
    public RespostaHttp admin(Requisicao requisicao) {
        return exigir(requisicao.cabecalho("Authorization", "Bearer " + tokenAdmin()));
    }

    /** Token de usuário pelo grant password (ROPC). Devolve o JSON do token endpoint. */
    public JsonNode tokenUsuario(String cliente, String usuario, String senha) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("grant_type", "password");
        campos.put("client_id", cliente);
        campos.put("username", usuario);
        campos.put("password", senha);
        campos.put("scope", "openid");
        String caminho = "/realms/" + Lab.REALM + "/protocol/openid-connect/token";
        return exigir(Requisicao.form(caminho, codificar(campos)).identidade(usuario + " via " + cliente)
                .cli(cliToken(caminho, campos))).getJson();
    }

    /** O token de admin, renovado quando falta menos de 10 s para vencer. */
    public synchronized String tokenAdmin() {
        if (tokenAdmin == null || System.currentTimeMillis() > venceEm) {
            Map<String, String> campos = new LinkedHashMap<>();
            campos.put("grant_type", "password");
            campos.put("client_id", "admin-cli");
            campos.put("username", adminUsuario);
            campos.put("password", adminSenha);
            String caminho = "/realms/master/protocol/openid-connect/token";
            JsonNode token = exigir(Requisicao.form(caminho, codificar(campos))
                    .cli("export KC_ADMIN_TOKEN=$(" + cliToken(caminho, campos) + " | jq -r .access_token)")).getJson();
            tokenAdmin = token.path("access_token").asString();
            venceEm = System.currentTimeMillis() + (token.path("expires_in").asLong(60) - 10) * 1000;
        }
        return tokenAdmin;
    }

    public void esquecerTokenAdmin() {
        tokenAdmin = null;
    }

    private static String cliToken(String caminho, Map<String, String> campos) {
        String dados = campos.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("&"));
        return "curl -s -X POST " + Lab.KEYCLOAK_HOST + caminho + " -d " + CliUtils.delimitar(dados);
    }

    private static String codificar(Map<String, String> campos) {
        return campos.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }
}
