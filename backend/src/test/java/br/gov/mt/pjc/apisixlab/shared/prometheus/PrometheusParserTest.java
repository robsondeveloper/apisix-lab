package br.gov.mt.pjc.apisixlab.shared.prometheus;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PrometheusParserTest {

    private static final String TEXTO = """
            # HELP apisix_http_status HTTP status codes per service in APISIX
            # TYPE apisix_http_status counter
            apisix_http_status{code="200",route="lab-whoami",matched_uri="/whoami/*",matched_host="",service="",consumer="",node="172.18.0.5",request_type="traditional_http",request_llm_model="",llm_model=""} 12
            apisix_http_status{code="429",route="lab-limites",matched_uri="/limites/*",matched_host="",service="",consumer="",node="",request_type="traditional_http",request_llm_model="",llm_model=""} 3
            apisix_http_latency_bucket{type="request",route="lab-whoami",service="",consumer="",node="172.18.0.5",request_type="traditional_http",request_llm_model="",llm_model="",le="+Inf"} 12
            apisix_http_latency_sum{type="request",route="lab-whoami",service="",consumer="",node="172.18.0.5",request_type="traditional_http",request_llm_model="",llm_model=""} 30.5
            apisix_etcd_reachable 1
            apisix_node_info{hostname="d4f\\"x"} 1
            linha quebrada sem valor{
            """;

    @Test
    void deveLerNomesRotulosEValores() {
        List<PrometheusParser.Amostra> amostras = PrometheusParser.ler(TEXTO);
        assertEquals(6, amostras.size());
        assertEquals("apisix_http_status", amostras.getFirst().nome());
        assertEquals("lab-whoami", amostras.getFirst().rotulo("route"));
        assertEquals(12, amostras.getFirst().valor());
        assertEquals("429", amostras.get(1).rotulo("code"));
        assertEquals("+Inf", amostras.get(2).rotulo("le"));
        assertEquals(30.5, amostras.get(3).valor());
        assertEquals("apisix_etcd_reachable", amostras.get(4).nome());
        assertEquals("d4f\"x", amostras.get(5).rotulo("hostname"));
    }
}
