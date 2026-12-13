package br.gov.mt.pjc.apisixlab.shared.util;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CliUtilsTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void deveMontarCurlDaAdminApiComAVariavelDaAdminKey() {
        assertEquals("curl -s -X PUT http://localhost:39180/apisix/admin/routes/lab-x -H \"X-API-KEY: $APISIX_ADMIN_KEY\" "
                        + "-H \"Content-Type: application/json\" -d '{\"uri\":\"/x/*\",\"desc\":\"d'\\''ávila\"}'",
                CliUtils.curlAdmin("PUT", "/apisix/admin/routes/lab-x", json.readTree("{\"uri\":\"/x/*\",\"desc\":\"d'ávila\"}")));
    }

    @Test
    void deveMontarCurlDoGatewayComTokenComoVariavel() {
        Map<String, String> cabecalhos = new LinkedHashMap<>();
        cabecalhos.put("Authorization", "Bearer $TOKEN");
        cabecalhos.put("X-Teste", "custa $5");
        assertEquals("curl -i 'http://localhost:39080/auth/headers?a=1' -H \"Authorization: Bearer $TOKEN\" -H \"X-Teste: custa \\$5\"",
                CliUtils.curlGateway("GET", "/auth/headers?a=1", cabecalhos, null));
    }

    @Test
    void deveDelimitarUrlComQueryString() {
        assertEquals("curl -s 'http://localhost:38401/admin/realms/lab/users?username=ana&exact=true' -H \"Authorization: Bearer $KC_ADMIN_TOKEN\"",
                CliUtils.curl("GET", "http://localhost:38401/admin/realms/lab/users?username=ana&exact=true",
                        List.of("Authorization: Bearer $KC_ADMIN_TOKEN"), null));
    }

    @Test
    void deveMandarRegoComQuebrasDeLinhaNoFormatoAnsiCPeloCurlInterno() {
        assertEquals("docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s -X PUT http://opa:8181/v1/policies/lab-gateway "
                        + "-H \"Content-Type: text/plain\" --data-binary $'package lab.gateway\\n\\nallow if input.x == \\'a\\'\\n'",
                CliUtils.curlInternoTexto("PUT", "http://opa:8181/v1/policies/lab-gateway", "text/plain",
                        "package lab.gateway\n\nallow if input.x == 'a'\n"));
    }

    @Test
    void deveMontarEtcdctlEValkeyCliNosContainers() {
        assertEquals("docker exec -it apisix-lab-etcd etcdctl get /apisix/routes/ --prefix --keys-only",
                CliUtils.etcdctl("/apisix/routes/", true, true));
        assertEquals("docker exec -it apisix-lab-valkey valkey-cli --scan --pattern 'plugin-limit-*'",
                CliUtils.valkeyCli("--scan", "--pattern", "plugin-limit-*"));
    }

    @Test
    void deveDelimitarSoQuandoPrecisa() {
        assertEquals("lab-whoami", CliUtils.delimitar("lab-whoami"));
        assertEquals("'a b'", CliUtils.delimitar("a b"));
        assertEquals("'{id}'", CliUtils.delimitar("{id}"));
        assertEquals("''", CliUtils.delimitar(""));
    }
}
