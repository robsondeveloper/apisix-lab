package br.gov.mt.pjc.apisixlab.features.sistema.resources;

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
class SistemaResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveMostrarOLabPreparadoEAPreparacaoIdempotente() {
        given().when().get("/v1/sistema/saude").then()
                .statusCode(200)
                .body("dados.estado", equalTo("ATIVO"))
                .body("dados.versao", equalTo("3.21.0"))
                .body("chamadas[0].alvo", equalTo("APISIX_ADMIN"))
                .body("chamadas[0].cli", containsString("X-API-KEY: $APISIX_ADMIN_KEY"));

        given().when().get("/v1/sistema/status").then()
                .statusCode(200)
                .body("dados.apisix.rotas", greaterThanOrEqualTo(8))
                .body("dados.apisix.consumers", greaterThanOrEqualTo(2))
                .body("dados.etcd.revisao", greaterThan(0))
                .body("dados.etcd.porTipo.routes", greaterThanOrEqualTo(8))
                .body("dados.dependencias.disponivel", everyItem(equalTo(true)))
                // As checagens de dependência (responde) são silenciosas: só as leituras aparecem no terminal
                .body("chamadas.alvo", hasItems("APISIX_ADMIN", "ETCD", "OPA"));

        // O preparar já rodou na subida: rodar de novo não cria nem muda nada
        given().contentType(ContentType.JSON).when().post("/v1/sistema/preparar").then()
                .statusCode(200)
                .body("dados.passos.size()", equalTo(28))
                .body("dados.passos.situacao", everyItem(equalTo("JA_EXISTIA")));

        given().when().get("/v1/sistema/credenciais").then()
                .statusCode(200)
                .body("dados.adminKey", equalTo("lab-admin-key-estudo"))
                .body("dados.personas.usuario", hasItems("ana", "bruno", "carla"))
                .body("dados.consumers.username", hasItems("lab-ana", "lab-app"))
                .body("dados.comandos", hasItem(containsString("etcdctl get /apisix/routes/ --prefix --keys-only")));
    }

    @Test
    void deveResponderEmPortuguesQuandoOMetodoNaoExiste() {
        given().when().get("/v1/sistema/preparar").then()
                .statusCode(405)
                .body("mensagem", containsString("Método HTTP não permitido"));
    }

    @Test
    void deveExplicarJsonInvalido() {
        given().contentType(ContentType.JSON).body("{\"metodo\":").when().post("/v1/gateway/requisicao").then()
                .statusCode(400)
                .body("mensagem", startsWith("JSON inválido"));
    }
}
