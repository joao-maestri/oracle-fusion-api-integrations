package io.github.joaomaestri.fusion;

/** Erro devolvido pelo Fusion, com status HTTP, corpo e URL para facilitar o debug. */
public class FusionException extends RuntimeException {
    private final int status;
    private final String body;
    private final String url;

    public FusionException(int status, String body, String url) {
        super("Fusion respondeu " + status + " em " + url + ": "
                + (body.length() > 500 ? body.substring(0, 500) : body));
        this.status = status;
        this.body = body;
        this.url = url;
    }

    public int status() { return status; }
    public String body() { return body; }
    public String url() { return url; }
}
