package br.gov.mt.pjc.apisixlab.shared.etcd;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EtcdClientTest {

    @Test
    void deveCalcularOFimDoPrefixoIncrementandoOUltimoByte() {
        assertEquals("/apisix0", EtcdClient.fimDoPrefixo("/apisix/"));
        assertEquals("/apisix/routet", EtcdClient.fimDoPrefixo("/apisix/routes"));
        // As chaves vão em UTF-8: "ÿ" são os bytes C3 BF, e o fim do intervalo é C3 C0
        assertEquals("\u00c3\u00c0", EtcdClient.fimDoPrefixo("\u00ff"));
    }

    @Test
    void deveCodificarChavesEmBase64() {
        assertEquals("L2FwaXNpeC8=", EtcdClient.base64("/apisix/"));
        assertEquals("L2FwaXNpeDA=", EtcdClient.base64(EtcdClient.fimDoPrefixo("/apisix/")));
    }
}
