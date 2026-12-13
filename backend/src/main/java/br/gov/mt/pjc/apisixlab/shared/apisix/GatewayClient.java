package br.gov.mt.pjc.apisixlab.shared.apisix;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.RajadaDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import br.gov.mt.pjc.apisixlab.shared.http.ClienteHttp;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import io.quarkus.arc.Arc;
import io.quarkus.arc.ManagedContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Requisições de teste ATRAVÉS do gateway (porta 39080). Nenhum status vira erro: 401, 403, 429, 502 e 504
 * são justamente o que os roteiros querem mostrar. O terminal recebe os cabeçalhos de resposta que contam o
 * que o gateway fez (X-RateLimit-*, X-Request-Id, X-APISIX-Upstream-Status...).
 */
@ApplicationScoped
public class GatewayClient extends ClienteHttp {

    /** Cabeçalhos de resposta que valem a pena mostrar, na ordem. */
    public static final List<String> CABECALHOS_INTERESSANTES = List.of(
            "server", "x-apisix-upstream-status", "x-ratelimit-limit", "x-ratelimit-remaining", "x-ratelimit-reset",
            "retry-after", "x-request-id", "x-gateway", "x-plugin-config", "x-canary", "access-control-allow-origin",
            "www-authenticate", "content-type", "location");

    /** Cabeçalhos de transporte que não ensinam nada sobre o gateway. */
    private static final java.util.Set<String> CABECALHOS_TRIVIAIS = java.util.Set.of("date", "content-length", "connection",
            "transfer-encoding", "keep-alive");
    private static final Pattern NOME_WHOAMI = Pattern.compile("(?m)^Name: (\\S+)");
    private static final int LIMITE_CORPO = 4000;

    @ConfigProperty(name = "apisix.gateway-url")
    String url;

    @Inject
    RegistroChamadas registro;

    @Override
    protected String alvo() {
        return ChamadaDto.ALVO_GATEWAY;
    }

    @Override
    public String url() {
        return url;
    }

    @Override
    protected String identidade() {
        return "cliente anônimo";
    }

    @Override
    protected String servico() {
        return "APISIX";
    }

    @Override
    protected Duration timeoutPadrao() {
        return Duration.ofSeconds(30);
    }

    @Override
    protected String cli(Requisicao requisicao) {
        return CliUtils.curlGateway(requisicao.getMetodo(), requisicao.getCaminho(), Map.of(), requisicao.corpoComoTexto());
    }

    /** Uma requisição pelo gateway. {@code cliCabecalhos} é o que vai na CLI (tokens como $TOKEN). */
    public RespostaGatewayDto enviar(String metodo, String caminho, Map<String, String> cabecalhos, String corpo,
                                     String identidade, Map<String, String> cliCabecalhos) {
        Requisicao requisicao = Requisicao.de(metodo, caminho).aceitarTodos()
                .identidade(identidade == null ? identidade() : identidade)
                .cli(CliUtils.curlGateway(metodo, caminho, cliCabecalhos == null ? cabecalhos : cliCabecalhos, corpo));
        if (corpo != null && !corpo.isEmpty()) {
            requisicao.texto(corpo, cabecalhos.getOrDefault("Content-Type", "application/json"));
        }
        cabecalhos.forEach((nome, valor) -> {
            if (!nome.equalsIgnoreCase("Content-Type")) {
                requisicao.cabecalho(nome, valor);
            }
        });
        CABECALHOS_INTERESSANTES.forEach(requisicao::mostrarCabecalhoResposta);
        RespostaHttp resposta = executar(requisicao);
        return converter(metodo, caminho, resposta);
    }

    public RespostaGatewayDto enviar(String metodo, String caminho, Map<String, String> cabecalhos) {
        return enviar(metodo, caminho, cabecalhos, null, null, null);
    }

    /**
     * {@code quantidade} requisições iguais, em sequência ou todas ao mesmo tempo (threads virtuais). Cada uma
     * vira uma chamada no terminal, na ordem em que terminou.
     */
    public RajadaDto rajada(String metodo, String caminho, Map<String, String> cabecalhos, int quantidade, boolean concorrentes,
                            String identidade, Map<String, String> cliCabecalhos) {
        long inicio = System.nanoTime();
        List<RespostaGatewayDto> respostas = new ArrayList<>();
        if (!concorrentes) {
            for (int i = 0; i < quantidade; i++) {
                respostas.add(enviar(metodo, caminho, cabecalhos, null, identidade, cliCabecalhos));
            }
        } else {
            // As threads virtuais não herdam o contexto de requisição: cada uma ativa o seu e as chamadas
            // registradas lá são copiadas para o registro desta requisição no fim.
            List<Future<Resultado>> futuros = new ArrayList<>();
            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < quantidade; i++) {
                    futuros.add(executor.submit(() -> emOutroContexto(metodo, caminho, cabecalhos, identidade, cliCabecalhos)));
                }
                for (Future<Resultado> futuro : futuros) {
                    Resultado resultado = futuro.get();
                    respostas.add(resultado.resposta());
                    resultado.chamadas().forEach(registro::registrar);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("rajada interrompida", e);
            } catch (ExecutionException e) {
                throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
            }
        }
        Map<String, Integer> porStatus = new TreeMap<>();
        Map<String, Integer> porServidor = new TreeMap<>();
        for (RespostaGatewayDto resposta : respostas) {
            porStatus.merge(String.valueOf(resposta.status()), 1, Integer::sum);
            if (resposta.servidor() != null) {
                porServidor.merge(resposta.servidor(), 1, Integer::sum);
            }
        }
        return new RajadaDto(quantidade, RegistroChamadas.duracaoMs(inicio), porStatus, porServidor, respostas);
    }

    private record Resultado(RespostaGatewayDto resposta, List<ChamadaDto> chamadas) {
    }

    private Resultado emOutroContexto(String metodo, String caminho, Map<String, String> cabecalhos, String identidade,
                                      Map<String, String> cliCabecalhos) {
        ManagedContext contexto = Arc.container().requestContext();
        contexto.activate();
        try {
            RegistroChamadas local = Arc.container().instance(RegistroChamadas.class).get();
            RespostaGatewayDto resposta = enviar(metodo, caminho, cabecalhos, null, identidade, cliCabecalhos);
            return new Resultado(resposta, local.chamadas());
        } finally {
            contexto.terminate();
        }
    }

    private RespostaGatewayDto converter(String metodo, String caminho, RespostaHttp resposta) {
        Map<String, String> cabecalhos = new LinkedHashMap<>();
        for (String nome : CABECALHOS_INTERESSANTES) {
            String valor = resposta.cabecalho(nome);
            if (valor != null) {
                cabecalhos.put(nome, MascaraUtils.mascararCabecalho(nome, valor));
            }
        }
        // Depois, qualquer outro (os definidos pelo response-rewrite, os do cors...), menos os triviais
        new java.util.TreeMap<>(resposta.getCabecalhos()).forEach((nome, valor) -> {
            if (!CABECALHOS_TRIVIAIS.contains(nome) && !nome.startsWith(":")) {
                cabecalhos.putIfAbsent(nome, MascaraUtils.mascararCabecalho(nome, valor));
            }
        });
        String corpo = resposta.getTexto();
        String servidor = null;
        if (corpo != null) {
            Matcher nome = NOME_WHOAMI.matcher(corpo);
            if (nome.find()) {
                servidor = nome.group(1);
            }
            corpo = MascaraUtils.mascararJwtsNoTexto(corpo);
            if (corpo.length() > LIMITE_CORPO) {
                corpo = MascaraUtils.truncar(corpo);
            }
        }
        boolean recusada = resposta.cabecalho("x-apisix-upstream-status") == null;
        return new RespostaGatewayDto(metodo, caminho, resposta.getStatus(), resposta.getDuracaoMs(), cabecalhos, corpo, servidor, recusada);
    }
}
