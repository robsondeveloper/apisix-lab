package br.gov.mt.pjc.apisixlab.features.autenticacao.resources;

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
class AutenticacaoResourceTest {

    private static final Map<String, Object> PADRAO = Map.of("modo", "key-auth", "esconderCredencial", true);

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    private void modo(Map<String, Object> modo) {
        given().contentType(ContentType.JSON).body(modo).when().put("/v1/autenticacao").then().statusCode(200)
                .body("dados.modo", equalTo(modo.get("modo")));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void deveIdentificarOConsumerPelaApikeyEEsconderACredencial() {
        modo(PADRAO);
        tentar("o key-auth valer", () -> status("GET", "/auth/headers", Map.of()), s -> s == 401);
        var resposta = gateway("GET", "/auth/headers", Map.of("apikey", "chave-da-ana"));
        assertEquals(200, resposta.getInt("dados.status"));
        String corpo = resposta.getString("dados.corpo");
        assertTrue(corpo.contains("\"X-Consumer-Username\"") && corpo.contains("lab-ana"), corpo);
        assertFalse(corpo.toLowerCase().contains("\"apikey\""), "hide_credentials: o upstream não pode ver a apikey");
        assertEquals(401, status("GET", "/auth/headers", Map.of("apikey", "chave-errada")));
    }

    @Test
    void deveAceitarBasicAuth() {
        modo(Map.of("modo", "basic-auth"));
        try {
            String basic = "Basic " + java.util.Base64.getEncoder().encodeToString("ana:senha-ana-123".getBytes());
            tentar("o basic-auth valer", () -> status("GET", "/auth/headers", Map.of("Authorization", basic)), s -> s == 200);
            assertEquals(401, status("GET", "/auth/headers", Map.of()));
        } finally {
            modo(PADRAO);
        }
    }

    @Test
    void deveValidarOJwtHs256GeradoPeloBackendERecusarOVencido() {
        modo(Map.of("modo", "jwt-auth", "esconderCredencial", true));
        try {
            String valido = given().contentType(ContentType.JSON).body(Map.of("expiraEmSegundos", 60)).post("/v1/autenticacao/jwt")
                    .then().statusCode(200).body("dados.payload.key", equalTo("lab-app-chave")).extract().path("dados.token");
            tentar("o jwt-auth valer", () -> status("GET", "/auth/headers", Map.of("Authorization", bearer(valido))), s -> s == 200);
            String vencido = given().contentType(ContentType.JSON).body(Map.of("expiraEmSegundos", -30)).post("/v1/autenticacao/jwt")
                    .then().statusCode(200).extract().path("dados.token");
            assertEquals(401, status("GET", "/auth/headers", Map.of("Authorization", bearer(vencido))));
        } finally {
            modo(PADRAO);
        }
    }

    @Test
    void deveValidarTokenDoKeycloakPorJwksEPorIntrospeccao() {
        String token = given().contentType(ContentType.JSON).body(Map.of("usuario", "ana")).post("/v1/autenticacao/keycloak/token")
                .then().statusCode(200).body("dados.payload.preferred_username", equalTo("ana"))
                .body("chamadas[0].alvo", equalTo("KEYCLOAK")).extract().path("dados.token");
        try {
            modo(Map.of("modo", "openid-connect", "validacao", "jwks"));
            tentar("o openid-connect (JWKS) valer", () -> status("GET", "/auth/headers", Map.of("Authorization", bearer(token))), s -> s == 200);
            assertEquals(401, status("GET", "/auth/headers", Map.of()));

            modo(Map.of("modo", "openid-connect", "validacao", "introspeccao"));
            given().get("/v1/autenticacao").then().body("dados.validacao", equalTo("introspeccao"))
                    // o client_secret do lab-gateway fica na rota, mas a resposta o mascara
                    .body("dados.rota.'openid-connect'.client_secret", equalTo("segr••••"));
            tentar("o openid-connect (introspecção) valer", () -> status("GET", "/auth/headers", Map.of("Authorization", bearer(token))),
                    s -> s == 200);
        } finally {
            modo(PADRAO);
        }
    }

    @Test
    void deveRecusarTokenExpiradoSemTolerancia() {
        modo(Map.of("modo", "openid-connect", "validacao", "jwks"));
        try {
            // teste-ropc-curto: token de 5 s; o backend espera ele vencer antes de devolver
            String vencido = given().contentType(ContentType.JSON).body(Map.of("usuario", "carla", "curto", true))
                    .post("/v1/autenticacao/keycloak/token").then().statusCode(200).extract().path("dados.token");
            var resposta = gateway("GET", "/auth/headers", Map.of("Authorization", bearer(vencido)));
            assertEquals(401, resposta.getInt("dados.status"));
            assertTrue(resposta.getString("dados.cabecalhos.www-authenticate").contains("expired"));
        } finally {
            modo(PADRAO);
        }
    }

    @Test
    void deveCompararJwksComIntrospeccaoERestaurarARota() {
        given().contentType(ContentType.JSON).body(Map.of("usuario", "bruno")).when().post("/v1/autenticacao/comparar").then()
                .statusCode(200)
                // 5 tokens × (1 primeira + 3 seguintes) em cada modo
                .body("dados.jwks.status.200", equalTo(20))
                .body("dados.introspeccao.status.200", equalTo(20))
                .body("dados.introspeccao.primeiraMs", greaterThan(0f))
                .body("dados.introspeccao.seguintesMs", greaterThan(0f));
        given().get("/v1/autenticacao").then().body("dados.modo", equalTo("key-auth"));
    }
}
