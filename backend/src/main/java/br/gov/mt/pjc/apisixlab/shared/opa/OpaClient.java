package br.gov.mt.pjc.apisixlab.shared.opa;

import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** API REST do OPA ({@code /v1/policies}, {@code /v1/data}, {@code /health}), só na rede interna. */
@ApplicationScoped
public class OpaClient extends ClienteHttp {

    @ConfigProperty(name = "opa.url")
    String url;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_OPA;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "anônimo (--authentication=off)";
    }

    @Override
    protected String servico() {
        return "OPA";
    }

    @Override
    protected String cli(Requisicao requisicao) {
        String destino = Lab.OPA_INTERNO + requisicao.getCaminho();
        if (requisicao.getTexto() != null) {
            return CliUtils.curlInternoTexto(requisicao.getMetodo(), destino, requisicao.getTipoTexto(), requisicao.getTexto());
        }
        return CliUtils.curlInterno(requisicao.getMetodo(), destino, requisicao.getCorpo());
    }
}
