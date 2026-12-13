package br.gov.mt.pjc.apisixlab.features.rotas.resources;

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
class RotasResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveCriarRotaQueValeSemReloadELerAMesmaChaveNoEtcd() {
        given().contentType(ContentType.JSON)
                .body(Map.of("uri", "/teste-rotas/*", "metodos", java.util.List.of("GET"), "upstreamId", "lab-whoami-v1"))
                .when().put("/v1/rotas/teste-rotas").then()
                .statusCode(200)
                .body("dados.gravado.uri", equalTo("/teste-rotas/*"))
                .body("dados.etcd.chave", equalTo("/apisix/routes/teste-rotas"))
                .body("dados.etcd.valor.upstream_id", equalTo("lab-whoami-v1"))
                .body("dados.etcd.modRevision", greaterThan(0))
                .body("chamadas.alvo", hasItems("APISIX_ADMIN", "ETCD"));
        try {
            tentar("a rota valer no gateway", () -> status("GET", "/teste-rotas/x", Map.of()), s -> s == 200);
            // Só GET: o POST não casa com a rota
            assertEquals(404, status("POST", "/teste-rotas/x", Map.of()));
            given().when().get("/v1/rotas").then().statusCode(200).body("dados.rotas.id", hasItems("lab-whoami", "teste-rotas"));
        } finally {
            given().when().delete("/v1/rotas/teste-rotas").then().statusCode(200).body("dados.removido", equalTo(true));
        }
        tentar("a rota sumir do gateway", () -> status("GET", "/teste-rotas/x", Map.of()), s -> s == 404);
    }

    @Test
    void deveHerdarPluginsDoServico() {
        given().contentType(ContentType.JSON).body(Map.of("upstreamId", "lab-httpbin", "prefixoRemovido", "/teste-loja"))
                .when().put("/v1/rotas/servicos/teste-servico").then().statusCode(200);
        given().contentType(ContentType.JSON).body(Map.of("uri", "/teste-loja/*", "servicoId", "teste-servico"))
                .when().put("/v1/rotas/teste-loja").then().statusCode(200);
        try {
            // /teste-loja/get → httpbin /get (o proxy-rewrite veio do serviço)
            tentar("a rota do serviço valer", () -> status("GET", "/teste-loja/get", Map.of()), s -> s == 200);
        } finally {
            given().delete("/v1/rotas/teste-loja");
            given().delete("/v1/rotas/servicos/teste-servico").then().statusCode(200);
        }
    }

    @Test
    void deveRecusarUpstreamEServicoJuntosEIdForaDoPadrao() {
        given().contentType(ContentType.JSON).body(Map.of("uri", "/x/*", "upstreamId", "lab-httpbin", "servicoId", "lab-x"))
                .when().put("/v1/rotas/teste-x").then().statusCode(400).body("mensagem", containsString("exatamente um"));
        given().contentType(ContentType.JSON).body(Map.of("uri", "/x/*", "upstreamId", "lab-httpbin"))
                .when().put("/v1/rotas/producao").then().statusCode(400);
    }

    @Test
    void deveTraduzirORecusadoPeloApisix() {
        given().contentType(ContentType.JSON).body(Map.of("uri", "/x/*", "upstreamId", "teste-nao-existe"))
                .when().put("/v1/rotas/teste-sem-upstream").then()
                .statusCode(400)
                .body("mensagem", startsWith("O APISIX recusou"));
    }
}
