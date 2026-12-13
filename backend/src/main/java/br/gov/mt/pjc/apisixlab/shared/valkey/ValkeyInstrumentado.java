package br.gov.mt.pjc.apisixlab.shared.valkey;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.http.DependenciaIndisponivelException;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import io.quarkus.redis.datasource.RedisDataSource;
import io.vertx.redis.client.Response;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;

/**
 * Ponto único de instrumentação do Valkey: executa um comando cru ({@code SCAN}, {@code TYPE}, {@code GET},
 * {@code HGETALL}, {@code TTL}) e registra a chamada com o {@code valkey-cli} equivalente.
 */
@ApplicationScoped
public class ValkeyInstrumentado {

    public static final String IDENTIDADE = "default (sem senha)";

    @Inject
    RedisDataSource redis;

    @Inject
    RegistroChamadas registro;

    /** Executa e devolve a resposta crua (null quando a chave não existe). */
    public Response executar(String cli, String comando, String... argumentos) {
        long inicio = System.nanoTime();
        try {
            Response resposta = redis.execute(comando, argumentos);
            registrar(cli, comando, argumentos, inicio, resposta == null ? "(nil)" : resposta.toString(), null);
            return resposta;
        } catch (RuntimeException e) {
            registrar(cli, comando, argumentos, inicio, null, "Sem resposta do Valkey: " + e.getClass().getSimpleName());
            throw new DependenciaIndisponivelException("Valkey", "valkey:6379", false, e);
        }
    }

    /** PING em silêncio (badge de saúde). */
    public boolean responde() {
        try {
            Response resposta = redis.execute("PING");
            return resposta != null && "PONG".equals(resposta.toString());
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void registrar(String cli, String comando, String[] argumentos, long inicio, String resposta, String erro) {
        if (!RegistroChamadas.ativo()) {
            return;
        }
        registro.registrar(new ChamadaDto(ChamadaDto.ALVO_VALKEY, cli, comando, String.join(" ", argumentos), null,
                RegistroChamadas.duracaoMs(inicio), IDENTIDADE, List.of(), null, MascaraUtils.truncar(resposta), erro));
    }
}
