package br.gov.mt.pjc.apisixlab.features.resiliencia.resources;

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
class ResilienciaResourceTest {

    private static final Map<String, Object> PADRAO = Map.of("timeoutSegundos", 1, "retries", 0, "disjuntor", true, "falhas", 3,
            "maxDisjuntorSegundos", 10, "codigoDisjuntor", 503);

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    private void configurar(Map<String, Object> config) {
        given().contentType(ContentType.JSON).body(config).when().put("/v1/resiliencia").then().statusCode(200);
    }

    @Test
    void deveCortarPeloTimeoutComRetriesNoMesmoNo() {
        configurar(Map.of("timeoutSegundos", 1, "retries", 2, "disjuntor", false, "falhas", 3, "maxDisjuntorSegundos", 10, "codigoDisjuntor", 503));
        try {
            dormir(300);
            var resposta = gateway("GET", "/resiliencia/delay/3", Map.of());
            assertEquals(504, resposta.getInt("dados.status"));
            // Com um nó só, os retries repetem o mesmo nó: 3 tentativas de 1 s
            assertEquals("504, 504, 504", resposta.getString("dados.cabecalhos.x-apisix-upstream-status"));
            assertTrue(resposta.getFloat("dados.duracaoMs") >= 2900);
        } finally {
            configurar(PADRAO);
        }
    }

    @Test
    void deveAbrirODisjuntorDepoisDasFalhas() {
        configurar(PADRAO);
        dormir(300);
        var rajada = rajada("/resiliencia/status/500", 6, Map.of(), false);
        assertEquals(java.util.List.of(500, 500, 500, 503, 503, 503), rajada.getList("dados.respostas.status"));
        assertTrue(rajada.getString("dados.respostas[5].corpo").contains("circuito aberto"));
        // Passado o tempo de quebra (2 s na primeira vez), uma requisição boa fecha o circuito
        aguardar("o circuito fechar", java.time.Duration.ofSeconds(15), () -> status("GET", "/resiliencia/get", Map.of()), s -> s == 200);
    }

    @Test
    void deveRecusarTempoDeQuebraAbaixoDoMinimo() {
        given().contentType(ContentType.JSON).body(Map.of("timeoutSegundos", 1, "retries", 0, "disjuntor", true, "falhas", 3,
                "maxDisjuntorSegundos", 2, "codigoDisjuntor", 503)).when().put("/v1/resiliencia").then().statusCode(400);
    }
}
