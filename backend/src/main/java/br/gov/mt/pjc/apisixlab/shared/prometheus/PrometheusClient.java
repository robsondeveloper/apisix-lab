package br.gov.mt.pjc.apisixlab.shared.prometheus;

import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Exportador Prometheus do APISIX ({@code /apisix/prometheus/metrics}, porta 29091). O texto é atualizado
 * a cada refresh_interval (2 s no lab), não a cada requisição.
 */
@ApplicationScoped
public class PrometheusClient extends ClienteHttp {

    public static final String CAMINHO = "/apisix/prometheus/metrics";

    @ConfigProperty(name = "apisix.prometheus-url")
    String url;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_PROMETHEUS;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "anônimo";
    }

    @Override
    protected String servico() {
        return "APISIX";
    }

    @Override
    protected String cli(Requisicao requisicao) {
        return "curl -s " + Lab.PROMETHEUS_HOST + requisicao.getCaminho();
    }

    public String metricas() {
        return exigir(Requisicao.get(CAMINHO)).getTexto();
    }
}
