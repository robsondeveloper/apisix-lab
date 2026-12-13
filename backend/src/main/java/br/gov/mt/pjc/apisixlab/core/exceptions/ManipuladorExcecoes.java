package br.gov.mt.pjc.apisixlab.core.exceptions;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.DependenciaIndisponivelException;
import br.gov.mt.pjc.apisixlab.shared.http.RecusadoException;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.List;

/**
 * Converte exceções num corpo JSON simples: {@code {"status", "mensagem", "chamadas"}}. As chamadas
 * feitas até o erro vão junto, para o terminal mostrar exatamente onde o APISIX, o etcd, o Keycloak ou o OPA recusou.
 *
 * <p>Erros de Bean Validation continuam com o formato padrão do Quarkus (status 400 + violations).
 */
public class ManipuladorExcecoes {

    private static final Logger LOG = Logger.getLogger(ManipuladorExcecoes.class);

    @Inject
    RegistroChamadas registro;

    @ServerExceptionMapper
    public Response mapear(WebApplicationException excecao) {
        int status = excecao.getResponse().getStatus();
        String mensagem = excecao.getMessage();
        // JSON malformado: o Quarkus REST embrulha o erro do Jackson num 400
        for (Throwable causa = excecao.getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof tools.jackson.core.JacksonException jackson) {
                return responder(400, "JSON inválido no corpo da requisição: " + jackson.getOriginalMessage());
            }
        }
        // As mensagens padrão do JAX-RS ("HTTP 404 Not Found") vêm em inglês
        if (mensagem == null || mensagem.startsWith("HTTP " + status)) {
            mensagem = switch (status) {
                case 404 -> "Endpoint não encontrado: confira o caminho em docs/API.md ou no Swagger (/q/swagger-ui).";
                case 405 -> "Método HTTP não permitido neste endpoint: confira docs/API.md.";
                case 406 -> "Formato de resposta não suportado: este endpoint responde JSON.";
                case 415 -> "Envie o corpo como JSON (Content-Type: application/json).";
                default -> "Requisição inválida (HTTP " + status + ").";
            };
        }
        return responder(status, mensagem);
    }

    @ServerExceptionMapper
    public Response mapear(RecusadoException excecao) {
        String servico = excecao.getServico();
        String caminho = excecao.getCaminho() == null ? "" : excecao.getCaminho().replaceFirst("\\?.*", "");
        return switch (excecao.getStatus()) {
            case 400, 409, 422 -> responder(400, "O " + servico + " recusou: " + excecao.getMessage());
            case 401 -> responder(401, "O " + servico + " recusou a credencial: " + excecao.getMessage()
                    + ("APISIX".equals(servico) ? ". A admin key do backend (APISIX_ADMIN_KEY) é a mesma do apisix/config.yaml?" : ""));
            case 403 -> responder(403, "O " + servico + " negou o acesso: " + excecao.getMessage()
                    + ("APISIX".equals(servico) ? ". O IP do backend está no allow_admin do apisix/config.yaml?" : ""));
            case 404 -> responder(404, "Não encontrado no " + servico + ": " + caminho + " — " + excecao.getMessage()
                    + ". Os objetos do lab existem? Use Preparar na tela Início.");
            case 503 -> responder(503, "O " + servico + " está indisponível: " + excecao.getMessage());
            default -> {
                LOG.errorf("%s respondeu %d em %s: %s", servico, excecao.getStatus(), caminho, excecao.getMessage());
                yield responder(502, "O " + servico + " respondeu com erro " + excecao.getStatus() + ": " + excecao.getMessage());
            }
        };
    }

    @ServerExceptionMapper
    public Response mapear(DependenciaIndisponivelException excecao) {
        LOG.warn(excecao.getMessage());
        return responder(excecao.isTimeout() ? 504 : 503, excecao.getMessage());
    }

    /** Corpo que não é JSON válido, ou com tipos errados (texto onde se espera número). */
    @ServerExceptionMapper
    public Response mapear(tools.jackson.core.JacksonException excecao) {
        return responder(Response.Status.BAD_REQUEST.getStatusCode(), "JSON inválido no corpo da requisição: " + excecao.getOriginalMessage());
    }

    @ServerExceptionMapper
    public Response mapear(IllegalArgumentException excecao) {
        return responder(400, excecao.getMessage());
    }

    private Response responder(int status, String mensagem) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErroDto(status, mensagem, chamadas()))
                .build();
    }

    private List<ChamadaDto> chamadas() {
        return RegistroChamadas.ativo() ? registro.chamadas() : List.of();
    }
}
