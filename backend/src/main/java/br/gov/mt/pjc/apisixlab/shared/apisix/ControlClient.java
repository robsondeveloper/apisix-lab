package br.gov.mt.pjc.apisixlab.shared.apisix;

import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Control API do APISIX (porta 9090, só na rede interna): {@code /v1/healthcheck} (estado dos nós com
 * health check), {@code /v1/schema}, {@code /v1/routes} (o que está na memória dos workers).
 */
@ApplicationScoped
public class ControlClient extends ClienteHttp {

    @ConfigProperty(name = "apisix.control-url")
    String url;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_CONTROL;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "anônimo (rede interna)";
    }

    @Override
    protected String servico() {
        return "APISIX";
    }

    @Override
    protected String cli(Requisicao requisicao) {
        return CliUtils.curlInterno(requisicao.getMetodo(), Lab.CONTROL_INTERNO + requisicao.getCaminho(), requisicao.getCorpo());
    }
}
