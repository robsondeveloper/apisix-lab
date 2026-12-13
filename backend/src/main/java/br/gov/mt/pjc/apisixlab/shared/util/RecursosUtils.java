package br.gov.mt.pjc.apisixlab.shared.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Lê arquivos de src/main/resources (políticas, dados, modelo do OpenFGA, bundle). */
public final class RecursosUtils {

    private RecursosUtils() {
    }

    public static String texto(String caminho) {
        try (InputStream entrada = Thread.currentThread().getContextClassLoader().getResourceAsStream(caminho)) {
            if (entrada == null) {
                throw new IllegalStateException("Recurso não encontrado: " + caminho);
            }
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
