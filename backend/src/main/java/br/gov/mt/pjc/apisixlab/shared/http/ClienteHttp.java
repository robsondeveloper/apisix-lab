package br.gov.mt.pjc.apisixlab.shared.http;

import jakarta.inject.Inject;

import java.time.Duration;
import java.util.Map;

/**
 * Base dos clientes HTTP do lab: cada subclasse diz o alvo do terminal, a URL base, quem é a identidade e
 * como fica a CLI equivalente. A execução e o registro da chamada ficam no {@link HttpInstrumentado}.
 */
public abstract class ClienteHttp {

    @Inject
    protected HttpInstrumentado http;

    /** APISIX_ADMIN, APISIX_CONTROL, ETCD, KEYCLOAK, OPA. */
    protected abstract String alvo();

    /** URL base (rede interna no container, localhost no quarkus:dev). */
    public abstract String url();

    protected abstract String identidade();

    /** Nome amigável para mensagens de erro: "APISIX", "etcd". */
    protected abstract String servico();

    /** CLI equivalente padrão (a requisição pode trazer outra). */
    protected abstract String cli(Requisicao requisicao);

    /** Cabeçalhos que vão em toda requisição (a admin key, um token). */
    protected Map<String, String> cabecalhosFixos() {
        return Map.of();
    }

    protected Duration timeoutPadrao() {
        return Duration.ofSeconds(15);
    }

    /** Executa e devolve a resposta qualquer que seja o status (o service decide o que fazer). */
    public RespostaHttp executar(Requisicao requisicao) {
        PedidoHttp.PedidoHttpBuilder pedido = PedidoHttp.builder()
                .alvo(alvo())
                .metodo(requisicao.getMetodo())
                .url(url() + requisicao.getCaminho())
                .caminho(requisicao.getCaminho())
                .corpo(requisicao.corpoComoTexto())
                .formulario(requisicao.isFormulario())
                .identidade(requisicao.getIdentidade() != null ? requisicao.getIdentidade() : identidade())
                .cli(requisicao.getCli() != null ? requisicao.getCli() : cli(requisicao))
                .statusAceitos(requisicao.getAceitos())
                .aceitarTodos(requisicao.isAceitarTodos())
                .registrada(!requisicao.isSilenciosa())
                .timeout(requisicao.getTimeout() != null ? requisicao.getTimeout() : timeoutPadrao())
                .servico(servico())
                .cabecalhosResposta(requisicao.getCabecalhosResposta().keySet());
        cabecalhosFixos().forEach(pedido::cabecalho);
        requisicao.getCabecalhos().forEach(pedido::cabecalho);
        if (requisicao.getTexto() != null && !requisicao.isFormulario()) {
            pedido.cabecalho("Content-Type", requisicao.getTipoTexto());
        }
        return http.executar(pedido.build());
    }

    /** Executa e exige sucesso (2xx ou um status aceito); senão lança {@link RecusadoException}. */
    public RespostaHttp exigir(Requisicao requisicao) {
        RespostaHttp resposta = executar(requisicao);
        if (!resposta.sucesso() && !requisicao.getAceitos().contains(resposta.getStatus())) {
            throw new RecusadoException(servico(), resposta.getStatus(), HttpInstrumentado.mensagemErro(resposta), requisicao.getCaminho());
        }
        return resposta;
    }

    /** GET em silêncio, sem exceção (health check, espera da subida). */
    public boolean responde(String caminho) {
        try {
            return executar(Requisicao.get(caminho).silenciosa().timeout(Duration.ofSeconds(2))).sucesso();
        } catch (DependenciaIndisponivelException e) {
            return false;
        }
    }
}
