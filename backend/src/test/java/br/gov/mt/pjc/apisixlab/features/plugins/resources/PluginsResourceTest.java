package br.gov.mt.pjc.apisixlab.features.plugins.resources;

import br.gov.mt.pjc.apisixlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static br.gov.mt.pjc.apisixlab.apoio.LabTeste.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class PluginsResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveReescreverRequisicaoERespostaEUsarOPluginConfig() {
        given().contentType(ContentType.JSON)
                .body(Map.of("cabecalhoUpstream", Map.of("nome", "X-Lab", "valor", "teste"),
                        "cabecalhoResposta", Map.of("nome", "X-Resposta", "valor", "ok"), "cors", true))
                .when().put("/v1/plugins/rota").then()
                .statusCode(200)
                .body("dados.rota.keySet()", hasItems("proxy-rewrite", "response-rewrite", "cors"));
        try {
            var resposta = tentar("os plugins valerem", () -> gateway("GET", "/plugins/headers", Map.of("Origin", "http://exemplo")),
                    r -> "ok".equals(r.getString("dados.cabecalhos.x-resposta")));
            assertTrue(resposta.getString("dados.corpo").contains("\"X-Lab\""), "o httpbin deveria ver o X-Lab");
            assertEquals("*", resposta.getString("dados.cabecalhos.access-control-allow-origin"));

            // Só o plugin config: o X-Plugin-Config vem dele
            given().contentType(ContentType.JSON).body(Map.of("usarPluginConfig", true)).put("/v1/plugins/rota").then()
                    .statusCode(200).body("dados.pluginConfigId", equalTo("lab-padrao"));
            tentar("o plugin config valer", () -> gateway("GET", "/plugins/get", Map.of()).getString("dados.cabecalhos.x-plugin-config"),
                    "lab-padrao"::equals);
        } finally {
            given().contentType(ContentType.JSON).body(Map.of()).put("/v1/plugins/rota").then().statusCode(200);
        }
    }

    @Test
    void deveAplicarAGlobalRuleATodasAsRotas() {
        given().contentType(ContentType.JSON).body(Map.of("ativo", true, "valor", "teste-global"))
                .when().put("/v1/plugins/global").then().statusCode(200).body("dados.globalRule", notNullValue());
        try {
            tentar("a global rule valer", () -> gateway("GET", "/whoami/", Map.of()).getString("dados.cabecalhos.x-gateway"),
                    "teste-global"::equals);
        } finally {
            given().contentType(ContentType.JSON).body(Map.of("ativo", false)).put("/v1/plugins/global").then()
                    .statusCode(200).body("dados.globalRule", nullValue());
        }
    }

    @Test
    void deveListarPluginsEMostrarOSchema() {
        given().get("/v1/plugins").then().statusCode(200).body("dados.disponiveis", hasItems("limit-count", "opa", "openid-connect"));
        given().get("/v1/plugins/schema/limit-count").then().statusCode(200).body("dados.properties.keySet()", hasItems("count", "time_window", "policy"));
        given().get("/v1/plugins/schema/plugin-que-nao-existe").then().statusCode(anyOf(is(400), is(404)));
    }
}
