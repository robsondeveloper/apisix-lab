package br.gov.mt.pjc.apisixlab.features.metricas.resources;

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
class MetricasResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveLerAsMetricasPorRota() {
        rajada("/whoami/", 3, Map.of(), false);
        // O exportador atualiza a cada refresh_interval (2 s no lab)
        aguardar("a rota lab-whoami aparecer nas métricas", java.time.Duration.ofSeconds(10),
                () -> given().get("/v1/metricas").jsonPath().<String>getList("dados.status.rota"), rotas -> rotas.contains("lab-whoami"));
        given().get("/v1/metricas").then()
                .statusCode(200)
                .body("dados.etcdAlcancavel", equalTo(true))
                .body("dados.latencia.rotulo", hasItems("request", "upstream", "apisix"))
                .body("dados.linhas", greaterThan(10))
                .body("chamadas[0].alvo", equalTo("PROMETHEUS"))
                .body("chamadas[0].cli", equalTo("curl -s http://localhost:29091/apisix/prometheus/metrics"));
    }

    @Test
    void deveReceberOsLogsDoHttpLoggerNoReceptor() {
        given().delete("/v1/receptor").then().statusCode(200);
        given().contentType(ContentType.JSON).body(Map.of("ativo", true, "lote", 2, "esperaSegundos", 1))
                .when().put("/v1/metricas/logger").then().statusCode(200).body("dados.ativo", equalTo(true));
        try {
            dormir(300);
            String requestId = gateway("GET", "/whoami/", Map.of()).getString("dados.cabecalhos.x-request-id");
            aguardar("o log chegar", java.time.Duration.ofSeconds(10),
                    () -> given().get("/v1/receptor").jsonPath().<String>getList("dados.logs.requestId"), ids -> ids.contains(requestId));
            given().get("/v1/receptor").then().body("dados.logs.find { it.requestId == '" + requestId + "' }.rota", equalTo("lab-whoami"));
        } finally {
            given().contentType(ContentType.JSON).body(Map.of("ativo", false)).put("/v1/metricas/logger").then()
                    .statusCode(200).body("dados.ativo", equalTo(false));
        }
    }
}
