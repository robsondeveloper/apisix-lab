package br.gov.mt.pjc.apisixlab.features.metricas.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Ligar o http-logger: lote = quantos registros por envio (padrão 5); espera = envia mesmo sem encher o lote
 * (padrão 3 s). Para desligar, basta {"ativo": false}.
 */
public record LoggerRequestDto(boolean ativo,
                               @Min(value = 1, message = "Lote mínimo 1") @Max(value = 1000, message = "Lote máximo 1000") Integer lote,
                               @Min(value = 1, message = "Espera mínima 1 s") @Max(value = 60, message = "Espera máxima 60 s") Integer esperaSegundos) {

    public int loteOuPadrao() {
        return lote == null ? 5 : lote;
    }

    public int esperaOuPadrao() {
        return esperaSegundos == null ? 3 : esperaSegundos;
    }
}
