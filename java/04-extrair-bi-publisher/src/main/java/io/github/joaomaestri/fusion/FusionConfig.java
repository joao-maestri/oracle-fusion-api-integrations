package io.github.joaomaestri.fusion;

import java.time.Duration;

/**
 * Configuração de acesso ao Fusion. Credenciais sempre por variável de ambiente, nunca no código.
 * Use Basic (username/password) ou OAuth 2.0 client credentials (tokenUrl/clientId/clientSecret/scope).
 */
public record FusionConfig(
        String baseUrl,
        String username,
        String password,
        String tokenUrl,
        String clientId,
        String clientSecret,
        String scope,
        Duration timeout,
        int maxRetries) {

    public static FusionConfig basic(String baseUrl, String username, String password) {
        return new FusionConfig(strip(baseUrl), username, password, null, null, null, null, Duration.ofSeconds(60), 3);
    }

    public static FusionConfig fromEnv() {
        String base = System.getenv("FUSION_BASE_URL");
        if (base == null || base.isBlank()) {
            throw new IllegalStateException("Defina FUSION_BASE_URL");
        }
        return new FusionConfig(
                strip(base),
                System.getenv("FUSION_USERNAME"),
                System.getenv("FUSION_PASSWORD"),
                System.getenv("FUSION_TOKEN_URL"),
                System.getenv("FUSION_CLIENT_ID"),
                System.getenv("FUSION_CLIENT_SECRET"),
                System.getenv("FUSION_SCOPE"),
                Duration.ofSeconds(Long.parseLong(env("FUSION_TIMEOUT", "60"))),
                Integer.parseInt(env("FUSION_MAX_RETRIES", "3")));
    }

    public boolean usaOAuth() {
        return tokenUrl != null && !tokenUrl.isBlank();
    }

    private static String env(String nome, String padrao) {
        String v = System.getenv(nome);
        return v == null || v.isBlank() ? padrao : v;
    }

    private static String strip(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
