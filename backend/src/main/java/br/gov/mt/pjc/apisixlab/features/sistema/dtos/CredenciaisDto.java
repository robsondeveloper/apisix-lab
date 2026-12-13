package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

import java.util.List;

/** Tudo o que se precisa para repetir os roteiros fora do lab. APENAS PARA ESTUDO. */
public record CredenciaisDto(List<EnderecoDto> enderecos, String adminKey, List<PersonaDto> personas,
                             List<ConsumerCredencialDto> consumers, List<String> comandos) {
}
