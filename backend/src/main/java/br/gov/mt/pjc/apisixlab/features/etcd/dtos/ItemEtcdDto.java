package br.gov.mt.pjc.apisixlab.features.etcd.dtos;

/** Uma chave listada (sem valor). */
public record ItemEtcdDto(String chave, long modRevision, long versao) {
}
