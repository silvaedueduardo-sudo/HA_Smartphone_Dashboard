package pt.eduardo.painelha.core;

import java.util.Collections;
import java.util.List;

/** Resultado da leitura do config.json. config() nunca é nulo. */
public final class ParseResult {
    private final boolean ok;
    private final Config config;
    private final List<String> errors;

    ParseResult(boolean ok, Config config, List<String> errors) {
        this.ok = ok;
        this.config = config;
        this.errors = Collections.unmodifiableList(errors);
    }

    public boolean ok() { return ok; }

    public Config config() { return config; }

    public List<String> errors() { return errors; }
}
