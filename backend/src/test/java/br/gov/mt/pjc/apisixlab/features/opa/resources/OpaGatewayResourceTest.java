package br.gov.mt.pjc.apisixlab.features.opa.resources;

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
class OpaGatewayResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
        given().contentType(ContentType.JSON).post("/v1/opa/politica/restaurar").then().statusCode(200);
    }

    private static io.restassured.response.ValidatableResponse testar(String usuario, String metodo, String caminho) {
        return given().contentType(ContentType.JSON).body(Map.of("usuario", usuario, "metodo", metodo, "caminho", caminho))
                .when().post("/v1/opa/testar").then().statusCode(200);
    }

    @Test
    void deveDeixarOClienteLerEProibirApagar() {
        testar("carla", "GET", "/opa/pedidos/1")
                .body("dados.decisao.allow", equalTo(true))
                .body("dados.gateway.status", equalTo(200))
                .body("dados.gateway.corpo", containsString("\"X-Usuario\""))
                .body("dados.input.request.headers.authorization", equalTo("Bearer eyJh••••"));
        testar("carla", "DELETE", "/opa/pedidos/1")
                .body("dados.decisao.allow", equalTo(false))
                .body("dados.decisao.reason", equalTo("carla (cliente) não pode DELETE em pedidos: só GET"))
                .body("dados.decisao.keySet()", not(hasItem("token")))
                .body("dados.gateway.status", equalTo(403))
                .body("dados.gateway.corpo", containsString("não pode DELETE"))
                .body("chamadas.alvo", hasItems("KEYCLOAK", "OPA", "GATEWAY"));
        testar("ana", "DELETE", "/opa/pedidos/1").body("dados.gateway.status", equalTo(200));
    }

    @Test
    void deveMudarADecisaoSoTrocandoAPolitica() {
        String liberaTudo = "package lab.gateway\n\nimport rego.v1\n\ndefault allow := true\n";
        given().contentType(ContentType.JSON).body(Map.of("rego", liberaTudo)).when().put("/v1/opa/politica").then()
                .statusCode(200).body("dados.politica", equalTo(liberaTudo));
        try {
            testar("carla", "DELETE", "/opa/pedidos/1").body("dados.gateway.status", equalTo(200));
        } finally {
            given().contentType(ContentType.JSON).post("/v1/opa/politica/restaurar").then().statusCode(200);
        }
        testar("carla", "DELETE", "/opa/pedidos/1").body("dados.gateway.status", equalTo(403));
    }

    @Test
    void deveRecusarPoliticaInvalida() {
        given().contentType(ContentType.JSON).body(Map.of("rego", "package lab.gateway\nallow := ")).when().put("/v1/opa/politica").then()
                .statusCode(400)
                .body("mensagem", startsWith("O OPA recusou"));
    }
}
