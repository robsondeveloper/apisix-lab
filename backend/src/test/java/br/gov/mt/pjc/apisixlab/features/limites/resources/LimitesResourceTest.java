package br.gov.mt.pjc.apisixlab.features.limites.resources;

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
class LimitesResourceTest {

    private static final Map<String, Object> PADRAO = Map.of("plugin", "limit-count", "politica", "local", "quantidade", 5, "janelaSegundos", 60);

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveRecusarCom429DepoisDaCotaComPoliticaLocal() {
        given().contentType(ContentType.JSON)
                .body(Map.of("plugin", "limit-count", "politica", "local", "quantidade", 4, "janelaSegundos", 30))
                .when().put("/v1/limites").then()
                .statusCode(200)
                .body("dados.configuracao.policy", equalTo("local"))
                .body("dados.configuracao.count", equalTo(4));
        try {
            dormir(300);
            var rajada = rajada("/limites/", 6, Map.of(), false);
            assertEquals(4, rajada.getInt("dados.porStatus.200"));
            assertEquals(2, rajada.getInt("dados.porStatus.429"));
            assertEquals("4", rajada.getString("dados.respostas[0].cabecalhos.x-ratelimit-limit"));
            assertEquals("3", rajada.getString("dados.respostas[0].cabecalhos.x-ratelimit-remaining"));
            assertTrue(rajada.getBoolean("dados.respostas[5].recusadaPeloGateway"));
        } finally {
            given().contentType(ContentType.JSON).body(PADRAO).put("/v1/limites").then().statusCode(200);
        }
    }

    @Test
    void deveRecusarCom429DepoisDaCotaEContarNoValkey() {
        given().contentType(ContentType.JSON)
                .body(Map.of("plugin", "limit-count", "politica", "redis", "quantidade", 3, "janelaSegundos", 30))
                .when().put("/v1/limites").then()
                .statusCode(200)
                .body("dados.plugin", equalTo("limit-count"))
                .body("dados.configuracao.policy", equalTo("redis"));
        try {
            dormir(300);
            var rajada = rajada("/limites/", 5, Map.of(), false);
            assertEquals(3, rajada.getInt("dados.porStatus.200"));
            assertEquals(2, rajada.getInt("dados.porStatus.429"));
            assertEquals("0", rajada.getString("dados.respostas[4].cabecalhos.x-ratelimit-remaining"));
            assertTrue(rajada.getBoolean("dados.respostas[4].recusadaPeloGateway"));

            given().get("/v1/limites/valkey").then()
                    .statusCode(200)
                    .body("dados.chave", hasItem(startsWith("plugin-limit-count:v1:/apisix/routes/lab-limites:")))
                    .body("dados.ttlSegundos", everyItem(greaterThan(0)))
                    .body("chamadas.alvo", hasItem("VALKEY"));
        } finally {
            given().contentType(ContentType.JSON).body(PADRAO).put("/v1/limites").then().statusCode(200);
        }
    }

    @Test
    void deveSegurarOExcedenteComLimitReq() {
        given().contentType(ContentType.JSON).body(Map.of("plugin", "limit-req", "taxa", 1, "burst", 2))
                .when().put("/v1/limites").then().statusCode(200).body("dados.plugin", equalTo("limit-req"));
        try {
            dormir(1200);
            var rajada = rajada("/limites/", 6, Map.of(), true);
            // 1 passa direto, 2 esperam a vez (burst), 3 são recusadas
            assertEquals(3, rajada.getInt("dados.porStatus.200"));
            assertEquals(3, rajada.getInt("dados.porStatus.429"));
            double maior = rajada.<Float>getList("dados.respostas.duracaoMs").stream().mapToDouble(Float::doubleValue).max().orElse(0);
            assertTrue(maior >= 1500, "o burst deveria esperar ~2 s, esperou " + maior + " ms");
        } finally {
            given().contentType(ContentType.JSON).body(PADRAO).put("/v1/limites").then().statusCode(200);
        }
    }

    @Test
    void deveValidarOPlugin() {
        given().contentType(ContentType.JSON).body(Map.of("plugin", "limit-tudo")).when().put("/v1/limites").then().statusCode(400);
    }
}
