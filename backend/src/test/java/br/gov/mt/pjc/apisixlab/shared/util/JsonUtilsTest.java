package br.gov.mt.pjc.apisixlab.shared.util;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonUtilsTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void deveAceitarCamposExtrasEValoresCifrados() {
        assertTrue(JsonUtils.contem(
                json.readTree("{\"id\":\"lab-ana\",\"plugins\":{\"key-auth\":{\"key\":\"$ENC$v1$x\",\"hide_credentials\":false}},\"update_time\":1}"),
                json.readTree("{\"plugins\":{\"key-auth\":{\"key\":\"chave-da-ana\"}}}")));
    }

    @Test
    void deveCompararNumerosPeloValor() {
        assertTrue(JsonUtils.contem(json.readTree("{\"nodes\":{\"whoami-v1:80\":1.0}}"), json.readTree("{\"nodes\":{\"whoami-v1:80\":1}}")));
    }

    @Test
    void deveDetectarDiferencas() {
        assertFalse(JsonUtils.contem(json.readTree("{\"uri\":\"/a/*\"}"), json.readTree("{\"uri\":\"/b/*\"}")));
        assertFalse(JsonUtils.contem(json.readTree("{}"), json.readTree("{\"plugins\":{}}")));
    }
}
