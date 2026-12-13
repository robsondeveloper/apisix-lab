package br.gov.mt.pjc.apisixlab.features.canary.resources;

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
class CanaryResourceTest {

    private static final Map<String, Object> PADRAO = Map.of("modo", "peso", "pesoV2", 10);

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    private void modo(Map<String, Object> modo) {
        given().contentType(ContentType.JSON).body(modo).when().put("/v1/canary").then().statusCode(200).body("dados.modo", equalTo(modo.get("modo")));
    }

    @Test
    void deveMandarUmaFatiaParaAV2PorPeso() {
        modo(Map.of("modo", "peso", "pesoV2", 50));
        try {
            tentar("50% na v2", () -> rajada("/canary/", 20, Map.of(), false).getInt("dados.porServidor.v2"), v -> v == 10);
        } finally {
            modo(PADRAO);
        }
    }

    @Test
    void deveDividir90Por10EmCemRequisicoes() {
        modo(Map.of("modo", "peso", "pesoV2", 10));
        // O traffic-split usa rodízio ponderado (determinístico): 100 requisições dão exatamente 90 e 10
        tentar("90/10", () -> rajada("/canary/", 100, Map.of(), false).getMap("dados.porServidor"),
                m -> Integer.valueOf(90).equals(m.get("v1")) && Integer.valueOf(10).equals(m.get("v2")));
    }

    @Test
    void deveMandarSoQuemTemOCabecalhoParaAV2EEspelhar() {
        given().delete("/v1/receptor").then().statusCode(200);
        modo(Map.of("modo", "cabecalho", "espelho", true));
        try {
            tentar("o cabeçalho X-Canary valer",
                    () -> rajada("/canary/", 4, Map.of("X-Canary", "sim"), false).getMap("dados.porServidor"), m -> Integer.valueOf(4).equals(m.get("v2")));
            assertEquals(4, rajada("/canary/", 4, Map.of(), false).getInt("dados.porServidor.v1"));
            aguardar("as cópias chegarem ao receptor", java.time.Duration.ofSeconds(5),
                    () -> given().get("/v1/receptor").jsonPath().getInt("dados.totalEspelhos"), n -> n >= 8);
            given().get("/v1/receptor").then().body("dados.espelhos[0].caminho", equalTo("/canary/"));
        } finally {
            modo(PADRAO);
        }
    }

    @Test
    void deveTrocarTudoNoBlueGreen() {
        modo(Map.of("modo", "blue-green", "upstreamAtivo", "v2"));
        try {
            tentar("tudo na v2", () -> rajada("/canary/", 6, Map.of(), false).getMap("dados.porServidor"), m -> Integer.valueOf(6).equals(m.get("v2")));
            given().get("/v1/canary").then().body("dados.upstreamAtivo", equalTo("v2"));
        } finally {
            modo(PADRAO);
        }
    }
}
