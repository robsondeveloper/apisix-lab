package br.gov.mt.pjc.apisixlab.features.etcd.resources;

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
class EtcdResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveListarAsChavesEMostrarCredenciaisCifradas() {
        given().queryParam("prefixo", "/apisix/routes/").when().get("/v1/etcd/chaves").then()
                .statusCode(200)
                .body("dados.revisao", greaterThan(0))
                .body("dados.chaves.chave", hasItem("/apisix/routes/lab-whoami"))
                .body("chamadas[0].alvo", equalTo("ETCD"))
                .body("chamadas[0].cli", containsString("etcdctl get /apisix/routes/ --prefix"));
        given().queryParam("chave", "/apisix/consumers/lab-ana").when().get("/v1/etcd/chave").then()
                .statusCode(200)
                .body("dados.valor.plugins.key-auth.key", startsWith("$ENC$"));
    }

    @Test
    void deveRecusarChavesForaDoApisix() {
        given().queryParam("prefixo", "/outra/").when().get("/v1/etcd/chaves").then().statusCode(400);
        given().queryParam("chave", "/apisix/routes/teste-nao-existe").when().get("/v1/etcd/chave").then().statusCode(404);
    }
}
