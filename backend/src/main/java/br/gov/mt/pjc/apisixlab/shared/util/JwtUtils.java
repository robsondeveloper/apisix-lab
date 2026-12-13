package br.gov.mt.pjc.apisixlab.shared.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

/**
 * JWT compacto feito à mão: base64url(cabeçalho) + "." + base64url(payload) + "." + base64url(HMAC-SHA256).
 * É o que o jwt-auth confere com o segredo do consumer. Decodificar não valida nada: só lê.
 */
public final class JwtUtils {

    private static final Base64.Encoder CODIFICADOR = Base64.getUrlEncoder().withoutPadding();

    private JwtUtils() {
    }

    public static String assinarHs256(JsonMapper json, ObjectNode payload, String segredo) {
        ObjectNode cabecalho = json.createObjectNode().put("alg", "HS256").put("typ", "JWT");
        String conteudo = codificar(json.writeValueAsString(cabecalho)) + "." + codificar(json.writeValueAsString(payload));
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return conteudo + "." + CODIFICADOR.encodeToString(mac.doFinal(conteudo.getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", e);
        }
    }

    /** Parte 0 (cabeçalho) ou 1 (payload) de um JWT, como JSON. MissingNode se não for um JWT. */
    public static JsonNode parte(JsonMapper json, String token, int indice) {
        try {
            String[] partes = token.split("\\.");
            return json.readTree(new String(Base64.getUrlDecoder().decode(partes[indice]), StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            return tools.jackson.databind.node.MissingNode.getInstance();
        }
    }

    private static String codificar(String texto) {
        return CODIFICADOR.encodeToString(texto.getBytes(StandardCharsets.UTF_8));
    }
}
