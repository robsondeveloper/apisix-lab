package br.gov.mt.pjc.apisixlab.shared.http;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import io.quarkus.arc.Arc;
import jakarta.enterprise.context.RequestScoped;

import java.util.ArrayList;
import java.util.List;

/**
 * Guarda, durante uma requisição HTTP, as chamadas feitas ao OPA, ao OpenFGA, ao binário {@code opa}
 * e ao mini-emissor.
 *
 * <p>É o coração didático do laboratório: os clientes instrumentados registram cada operação aqui
 * e o envelope {@link ResultadoDto} devolve a lista ao frontend. Fora de uma requisição (a preparação
 * na subida, por exemplo) nada é registrado.
 */
@RequestScoped
public class RegistroChamadas {

    private final List<ChamadaDto> chamadas = new ArrayList<>();
    private long inicioNanos = System.nanoTime();

    /** true quando há uma requisição HTTP em andamento (o registro existe). */
    public static boolean ativo() {
        return Arc.container() != null && Arc.container().requestContext().isActive();
    }

    /** Reinicia o cronômetro; chamado por um filtro no início de cada requisição. */
    public void iniciar() {
        inicioNanos = System.nanoTime();
    }

    public void registrar(ChamadaDto chamada) {
        chamadas.add(chamada);
    }

    public List<ChamadaDto> chamadas() {
        return List.copyOf(chamadas);
    }

    public <T> ResultadoDto<T> resultado(T dados) {
        return new ResultadoDto<>(dados, List.copyOf(chamadas), duracaoMs(inicioNanos));
    }

    /** Milissegundos desde {@code inicio}, com uma casa decimal. */
    public static double duracaoMs(long inicioNanos) {
        return Math.round((System.nanoTime() - inicioNanos) / 100_000.0) / 10.0;
    }
}
