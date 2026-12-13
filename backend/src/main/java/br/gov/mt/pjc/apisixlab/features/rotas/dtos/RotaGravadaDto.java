package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChaveEtcdDto;
import tools.jackson.databind.JsonNode;

/** O JSON enviado, o que a Admin API gravou e a mesma chave lida direto do etcd. */
public record RotaGravadaDto(String id, JsonNode enviado, JsonNode gravado, ChaveEtcdDto etcd) {
}
