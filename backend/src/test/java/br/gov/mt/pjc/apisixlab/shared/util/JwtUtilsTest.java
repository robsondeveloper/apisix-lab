package br.gov.mt.pjc.apisixlab.shared.util;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtUtilsTest {

    private final JsonMapper json = JsonMapper.builder().build();

    /** HMAC é determinístico: o mesmo payload e segredo geram o mesmo token. */
    @Test
    void deveAssinarHs256DeFormaDeterministica() {
        ObjectNode payload = json.createObjectNode().put("key", "k");
        String token = JwtUtils.assinarHs256(json, payload, "s");
        assertEquals(3, token.split("\\.").length);
        assertEquals("HS256", JwtUtils.parte(json, token, 0).path("alg").asString());
        assertEquals("k", JwtUtils.parte(json, token, 1).path("key").asString());
        assertEquals(token, JwtUtils.assinarHs256(json, payload, "s"));
    }
}
