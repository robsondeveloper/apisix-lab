package br.gov.mt.pjc.apisixlab.features.gateway.resources;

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
class GatewayResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveDistinguirRespostaDoUpstreamDeRecusaDoGateway() {
        given().contentType(ContentType.JSON).body(Map.of("metodo", "GET", "caminho", "/whoami/"))
                .when().post("/v1/gateway/requisicao").then()
                .statusCode(200)
                .body("dados.status", equalTo(200))
                .body("dados.servidor", in(new String[]{"v1", "v2"}))
                .body("dados.recusadaPeloGateway", equalTo(false))
                .body("dados.cabecalhos.x-apisix-upstream-status", equalTo("200"))
                .body("dados.cabecalhos.x-request-id", notNullValue())
                .body("chamadas[0].alvo", equalTo("GATEWAY"))
                .body("chamadas[0].cli", equalTo("curl -i http://localhost:39080/whoami/"));

        given().contentType(ContentType.JSON).body(Map.of("metodo", "GET", "caminho", "/nao-existe"))
                .when().post("/v1/gateway/requisicao").then()
                .statusCode(200)
                .body("dados.status", equalTo(404))
                .body("dados.recusadaPeloGateway", equalTo(true))
                .body("dados.corpo", containsString("404 Route Not Found"));
    }

    @Test
    void deveContarARajadaPorServidor() {
        var rajada = rajada("/whoami/", 10, Map.of(), false);
        assertEquals(10, rajada.getInt("dados.porStatus.200"));
        assertEquals(10, rajada.getInt("dados.porServidor.v1") + rajada.getInt("dados.porServidor.v2"));
    }

    @Test
    void deveValidarOCaminho() {
        given().contentType(ContentType.JSON).body(Map.of("metodo", "GET", "caminho", "sem-barra"))
                .when().post("/v1/gateway/requisicao").then()
                .statusCode(400);
    }
}
