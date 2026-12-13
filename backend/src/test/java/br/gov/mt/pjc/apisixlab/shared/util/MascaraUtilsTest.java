package br.gov.mt.pjc.apisixlab.shared.util;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MascaraUtilsTest {

    private static final String JWT = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJjYXJsYSJ9.c2lnbmF0dXJh";
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void deveMostrarSoOsQuatroPrimeirosCaracteresDeValoresLongos() {
        assertEquals("lab-••••", MascaraUtils.mascarar("lab-admin-key-estudo"));
        assertEquals("••••", MascaraUtils.mascarar("s3cr3ta"), "valor curto: mostrar 4 caracteres revelaria quase tudo");
    }

    @Test
    void deveMascararCredenciaisDeConsumerMasNaoOutrasChaves() {
        JsonNode original = json.readTree("{\"plugins\":{\"key-auth\":{\"key\":\"chave-da-ana\"},"
                + "\"basic-auth\":{\"username\":\"ana\",\"password\":\"senha-ana-123\"},"
                + "\"jwt-auth\":{\"key\":\"lab-app-chave\",\"secret\":\"$ENC$v1$abc\"},"
                + "\"limit-count\":{\"key\":\"remote_addr\"}}}");
        JsonNode mascarado = MascaraUtils.mascarar(original);
        assertEquals("chav••••", mascarado.at("/plugins/key-auth/key").asString());
        assertEquals("senh••••", mascarado.at("/plugins/basic-auth/password").asString());
        assertEquals("ana", mascarado.at("/plugins/basic-auth/username").asString());
        assertEquals("lab-app-chave", mascarado.at("/plugins/jwt-auth/key").asString(), "no jwt-auth a key só identifica o consumer");
        assertEquals("$ENC$v1$abc", mascarado.at("/plugins/jwt-auth/secret").asString(), "valor cifrado não é o segredo");
        assertEquals("remote_addr", mascarado.at("/plugins/limit-count/key").asString());
        assertEquals("chave-da-ana", original.at("/plugins/key-auth/key").asString(), "o original não pode mudar");
    }

    @Test
    void deveMascararCabecalhosDeCredencial() {
        assertEquals("lab-••••", MascaraUtils.mascararCabecalho("X-API-KEY", "lab-admin-key-estudo"));
        assertEquals("chav••••", MascaraUtils.mascararCabecalho("apikey", "chave-da-ana"));
        assertEquals("Bearer eyJh••••", MascaraUtils.mascararCabecalho("Authorization", "Bearer " + JWT));
        assertEquals("application/json", MascaraUtils.mascararCabecalho("Content-Type", "application/json"));
    }

    @Test
    void deveMascararJwtsNoMeioDoTexto() {
        assertEquals("token=eyJh•••• fim", MascaraUtils.mascararJwtsNoTexto("token=" + JWT + " fim"));
    }

    @Test
    void deveTruncarTextosLongos() {
        String truncado = MascaraUtils.truncar("x".repeat(5000));
        assertTrue(truncado.length() < 4100);
        assertTrue(truncado.startsWith("x".repeat(4000)));
    }
}
