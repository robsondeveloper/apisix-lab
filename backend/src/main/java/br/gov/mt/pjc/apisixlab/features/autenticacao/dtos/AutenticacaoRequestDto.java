package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Modo de proteção da rota lab-auth. */
public record AutenticacaoRequestDto(
        @NotBlank(message = "Informe o modo") @Pattern(regexp = "^(nenhum|key-auth|basic-auth|jwt-auth|openid-connect)$",
                message = "Modo: nenhum, key-auth, basic-auth, jwt-auth ou openid-connect") String modo,
        @Pattern(regexp = "^(jwks|introspeccao)$", message = "Validação: jwks ou introspeccao") String validacao,
        boolean esconderCredencial) {
}
