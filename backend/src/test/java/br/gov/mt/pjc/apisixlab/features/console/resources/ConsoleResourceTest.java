package br.gov.mt.pjc.apisixlab.features.console.resources;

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
class ConsoleResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    private static io.restassured.response.ValidatableResponse console(String destino, String metodo, String caminho, String corpo) {
        var pedido = new java.util.HashMap<String, Object>(Map.of("destino", destino, "metodo", metodo, "caminho", caminho));
        if (corpo != null) {
            pedido.put("corpo", corpo);
        }
        return given().contentType(ContentType.JSON).body(pedido).when().post("/v1/console").then();
    }

    @Test
    void deveLerAAdminApiMascarandoCredenciais() {
        console("ADMIN", "GET", "/apisix/admin/consumers/lab-ana", null).statusCode(200)
                .body("dados.status", equalTo(200))
                .body("dados.corpo", containsString("lab-ana"))
                .body("dados.corpo", not(containsString("chave-da-ana")));
    }

    @Test
    void deveEscreverSoEmObjetosDoLab() {
        console("ADMIN", "PUT", "/apisix/admin/routes/teste-console", "{\"uri\":\"/teste-console\",\"upstream_id\":\"lab-httpbin\"}")
                .statusCode(200).body("dados.status", anyOf(is(200), is(201)));
        console("ADMIN", "DELETE", "/apisix/admin/routes/teste-console", null).statusCode(200).body("dados.status", equalTo(200));
        console("ADMIN", "PUT", "/apisix/admin/routes/producao", "{}").statusCode(400).body("mensagem", containsString("lab- ou teste-"));
        console("ADMIN", "PUT", "/apisix/admin/ssls/teste-x", "{}").statusCode(400);
        console("ADMIN", "PUT", "/apisix/admin/routes/teste-x", "não é json").statusCode(400).body("mensagem", containsString("JSON válido"));
    }

    @Test
    void deveDevolverAsRespostasDeErroDoApisixSemFalhar() {
        console("ADMIN", "GET", "/apisix/admin/routes/teste-nao-existe", null).statusCode(200).body("dados.status", equalTo(404));
        console("GATEWAY", "GET", "/whoami/", null).statusCode(200).body("dados.status", equalTo(200));
    }
}
