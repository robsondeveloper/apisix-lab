package br.gov.mt.pjc.apisixlab.shared.dtos;

/** Uma chave do etcd já decodificada (base64 → texto → JSON). */
public record ChaveEtcdDto(String chave, Object valor, long createRevision, long modRevision, long versao, long revisaoCluster) {
}
