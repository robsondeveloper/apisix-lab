package br.gov.mt.pjc.apisixlab.features.balanceamento.resources;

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
class BalanceamentoResourceTest {

    private static final Map<String, Object> PADRAO = Map.of("tipo", "roundrobin", "pesoV1", 1, "pesoV2", 1);

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveRespeitarOsPesos() {
        given().contentType(ContentType.JSON).body(Map.of("tipo", "roundrobin", "pesoV1", 3, "pesoV2", 1))
                .when().put("/v1/balanceamento").then()
                .statusCode(200)
                .body("dados.pesos.'whoami-v1:80'", equalTo(3))
                .body("chamadas[0].metodo", equalTo("PATCH"));
        try {
            // roundrobin ponderado é determinístico: 40 requisições → 30 e 10
            tentar("os pesos 3:1 valerem", () -> rajada("/whoami/", 40, Map.of(), false).getInt("dados.porServidor.v1"), v -> v == 30);
        } finally {
            given().contentType(ContentType.JSON).body(PADRAO).put("/v1/balanceamento").then().statusCode(200);
        }
    }

    @Test
    void deveFixarOClienteNoMesmoNoComChash() {
        given().contentType(ContentType.JSON).body(Map.of("tipo", "chash", "pesoV1", 1, "pesoV2", 1, "chave", "http_x_cliente"))
                .when().put("/v1/balanceamento").then()
                .statusCode(200)
                .body("dados.tipo", equalTo("chash"))
                .body("dados.chave", equalTo("http_x_cliente"));
        try {
            dormir(300);
            for (String cliente : new String[]{"a", "b", "c"}) {
                Map<String, Object> porServidor = rajada("/whoami/", 6, Map.of("X-Cliente", cliente), false).getMap("dados.porServidor");
                assertEquals(1, porServidor.size(), "o cliente " + cliente + " caiu em mais de um nó: " + porServidor);
            }
        } finally {
            given().contentType(ContentType.JSON).body(PADRAO).put("/v1/balanceamento").then().statusCode(200);
        }
    }

    @Test
    void deveMostrarOsNosPeloHealthCheckAtivo() {
        given().contentType(ContentType.JSON).body(Map.of("tipo", "roundrobin", "pesoV1", 1, "pesoV2", 1, "healthCheckAtivo", true))
                .when().put("/v1/balanceamento").then().statusCode(200).body("dados.healthCheckAtivo", equalTo(true));
        try {
            // O checker nasce na primeira requisição que usa o upstream
            rajada("/whoami/", 2, Map.of(), false);
            aguardar("os dois nós saudáveis", java.time.Duration.ofSeconds(10),
                    () -> given().get("/v1/balanceamento").jsonPath().<String>getList("dados.nos.estado"),
                    estados -> estados.size() == 2 && estados.stream().allMatch("healthy"::equals));
            given().get("/v1/balanceamento").then().body("chamadas.alvo", hasItem("APISIX_CONTROL"));
        } finally {
            given().contentType(ContentType.JSON).body(PADRAO).put("/v1/balanceamento").then().statusCode(200)
                    .body("dados.healthCheckAtivo", equalTo(false));
        }
    }

    @Test
    void deveRecusarPesosZerados() {
        given().contentType(ContentType.JSON).body(Map.of("tipo", "roundrobin", "pesoV1", 0, "pesoV2", 0))
                .when().put("/v1/balanceamento").then().statusCode(400);
    }
}
