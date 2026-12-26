package pt.eduardo.painelha.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lê o config.json. Campos em falta ou inválidos ficam com o valor por defeito e
 * geram uma mensagem de erro; JSON ilegível devolve ok()=false e a configuração por defeito.
 */
public final class ConfigParser {

    private static final Pattern TIME = Pattern.compile("^([01]?\\d|2[0-3]):([0-5]\\d)$");
    private static final List<String> DAY_NAMES = Arrays.asList("seg", "ter", "qua", "qui", "sex", "sab", "dom");

    private ConfigParser() {}

    public static ParseResult parse(String json, String deviceModel) {
        return parse(json, deviceModel, null);
    }

    /**
     * Como parse(json, deviceModel), mas aplica por cima as escolhas feitas no próprio
     * telemóvel (localOverrides, JSON com a mesma estrutura). Ordem: geral, dispositivo, local.
     */
    public static ParseResult parse(String json, String deviceModel, String localOverrides) {
        List<String> errors = new ArrayList<>();
        JsonElement root;
        try {
            root = JsonParser.parseString(json == null ? "" : json);
        } catch (JsonParseException e) {
            errors.add("JSON inválido: " + e.getMessage());
            return new ParseResult(false, Config.defaults(), errors);
        }
        if (root == null || !root.isJsonObject()) {
            errors.add("O ficheiro tem de conter um objeto JSON { ... }.");
            return new ParseResult(false, Config.defaults(), errors);
        }

        JsonObject obj = root.getAsJsonObject().deepCopy();
        JsonElement devices = obj.remove("dispositivos");
        if (devices != null && devices.isJsonObject() && deviceModel != null) {
            JsonElement override = devices.getAsJsonObject().get(deviceModel);
            if (override != null && override.isJsonObject()) {
                merge(obj, override.getAsJsonObject());
            }
        }
        if (localOverrides != null && !localOverrides.trim().isEmpty()) {
            try {
                JsonElement local = JsonParser.parseString(localOverrides);
                if (local.isJsonObject()) {
                    merge(obj, local.getAsJsonObject());
                } else {
                    errors.add("Definições do telemóvel inválidas; ignoradas.");
                }
            } catch (JsonParseException e) {
                errors.add("Definições do telemóvel inválidas; ignoradas.");
            }
        }

        Reader r = new Reader(obj, errors);
        Config c = new Config();
        c.url = r.string("url", c.url);
        c.ecra = r.choice("ecra", c.ecra, new String[] {"auto", "ligado", "desligado"},
                new ScreenMode[] {ScreenMode.AUTO, ScreenMode.ON, ScreenMode.OFF});
        c.tema = r.choice("tema", c.tema, new String[] {"escuro", "claro", "auto"},
                new ThemeMode[] {ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.AUTO});
        c.recarregarHoras = r.integer("recarregar_horas", c.recarregarHoras, 0);
        c.releituraSegundos = r.integer("releitura_segundos", c.releituraSegundos, 10);
        c.apagarAposSegundos = r.integer("apagar_apos_segundos", c.apagarAposSegundos, 0);
        c.pin = r.string("pin", c.pin);

        Reader brilho = r.child("brilho");
        c.brilhoAutomatico = brilho.bool("automatico", c.brilhoAutomatico);
        c.brilhoFixo = brilho.percent("fixo", c.brilhoFixo);
        c.brilhoCurva = brilho.curve("curva", c.brilhoCurva);

        Reader horario = r.child("horario");
        c.horarioAtivo = horario.bool("ativo", c.horarioAtivo);
        c.acordarToqueMinutos = horario.integer("acordar_toque_minutos", c.acordarToqueMinutos, 1);
        c.periodos = horario.periods("desligado", c.periodos);

        Reader antiQueima = r.child("anti_queima");
        c.antiQueimaAtivo = antiQueima.bool("ativo", c.antiQueimaAtivo);
        c.antiQueimaPixeis = antiQueima.integer("pixeis", c.antiQueimaPixeis, 0);
        c.antiQueimaMinutos = antiQueima.integer("minutos", c.antiQueimaMinutos, 1);

        Reader proximidade = r.child("proximidade");
        c.proximidadeAtivo = proximidade.bool("ativo", c.proximidadeAtivo);
        c.proximidadeModo = proximidade.choice("modo", c.proximidadeModo, new String[] {"acenar", "tapado"},
                new ProximityMode[] {ProximityMode.WAVE, ProximityMode.COVER});

        Reader movimento = r.child("movimento");
        c.movimentoAtivo = movimento.bool("ativo", c.movimentoAtivo);
        c.movimentoSensibilidade = movimento.choice("sensibilidade", c.movimentoSensibilidade,
                new String[] {"baixa", "media", "alta"},
                new MotionSensitivity[] {MotionSensitivity.LOW, MotionSensitivity.MEDIUM, MotionSensitivity.HIGH});

        Reader bateria = r.child("bateria");
        c.bateriaFecharAposSegundos = bateria.integer("fechar_apos_segundos", c.bateriaFecharAposSegundos, 3);

        return new ParseResult(true, c, errors);
    }

    /** Objetos fundem-se recursivamente; listas e valores simples substituem. */
    static void merge(JsonObject base, JsonObject over) {
        for (Map.Entry<String, JsonElement> e : over.entrySet()) {
            JsonElement current = base.get(e.getKey());
            if (current != null && current.isJsonObject() && e.getValue().isJsonObject()) {
                merge(current.getAsJsonObject(), e.getValue().getAsJsonObject());
            } else {
                base.add(e.getKey(), e.getValue().deepCopy());
            }
        }
    }

    /** Lê campos de um objeto, registando erros com o caminho completo do campo. */
    private static final class Reader {
        private final JsonObject obj;
        private final List<String> errors;
        private final String prefix;

        Reader(JsonObject obj, List<String> errors) {
            this(obj, errors, "");
        }

        private Reader(JsonObject obj, List<String> errors, String prefix) {
            this.obj = obj;
            this.errors = errors;
            this.prefix = prefix;
        }

        private JsonElement get(String key) {
            JsonElement e = obj == null ? null : obj.get(key);
            return (e == null || e.isJsonNull()) ? null : e;
        }

        private void error(String key, String message) {
            errors.add("Campo \"" + prefix + key + "\": " + message);
        }

        Reader child(String key) {
            JsonElement e = get(key);
            if (e == null) {
                return new Reader(null, errors, prefix + key + ".");
            }
            if (!e.isJsonObject()) {
                error(key, "tem de ser um objeto { ... }; a usar valores por defeito.");
                return new Reader(null, errors, prefix + key + ".");
            }
            return new Reader(e.getAsJsonObject(), errors, prefix + key + ".");
        }

        String string(String key, String def) {
            JsonElement e = get(key);
            if (e == null) return def;
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) return e.getAsString();
            error(key, "tem de ser texto entre aspas.");
            return def;
        }

        boolean bool(String key, boolean def) {
            JsonElement e = get(key);
            if (e == null) return def;
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) return e.getAsBoolean();
            error(key, "tem de ser true ou false.");
            return def;
        }

        int integer(String key, int def, int min) {
            JsonElement e = get(key);
            if (e == null) return def;
            Integer v = asInt(e);
            if (v == null) {
                error(key, "tem de ser um número inteiro.");
                return def;
            }
            if (v < min) {
                error(key, "tem de ser pelo menos " + min + ".");
                return def;
            }
            return v;
        }

        int percent(String key, int def) {
            JsonElement e = get(key);
            if (e == null) return def;
            Integer v = asInt(e);
            if (v == null || v < 0 || v > 100) {
                error(key, "tem de ser um número de 0 a 100.");
                return def;
            }
            return v;
        }

        <T> T choice(String key, T def, String[] names, T[] values) {
            JsonElement e = get(key);
            if (e == null) return def;
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
                String s = e.getAsString().trim().toLowerCase(Locale.ROOT);
                for (int i = 0; i < names.length; i++) {
                    if (names[i].equals(s)) return values[i];
                }
            }
            error(key, "valor desconhecido; use " + String.join(", ", names) + ".");
            return def;
        }

        int[][] curve(String key, int[][] def) {
            JsonElement e = get(key);
            if (e == null) return def;
            String message = "tem de ser uma lista [[lux, %], ...] com lux crescente e % de 0 a 100.";
            if (!e.isJsonArray() || e.getAsJsonArray().size() == 0) {
                error(key, message);
                return def;
            }
            JsonArray arr = e.getAsJsonArray();
            int[][] out = new int[arr.size()][];
            for (int i = 0; i < arr.size(); i++) {
                JsonElement p = arr.get(i);
                if (!p.isJsonArray() || p.getAsJsonArray().size() != 2) {
                    error(key, message);
                    return def;
                }
                Integer lux = asInt(p.getAsJsonArray().get(0));
                Integer pct = asInt(p.getAsJsonArray().get(1));
                if (lux == null || pct == null || lux < 0 || pct < 0 || pct > 100
                        || (i > 0 && lux <= out[i - 1][0])) {
                    error(key, message);
                    return def;
                }
                out[i] = new int[] {lux, pct};
            }
            return out;
        }

        List<OffPeriod> periods(String key, List<OffPeriod> def) {
            JsonElement e = get(key);
            if (e == null) return def;
            if (!e.isJsonArray()) {
                error(key, "tem de ser uma lista de períodos [{\"de\":\"23:30\",\"ate\":\"07:00\"}].");
                return def;
            }
            List<OffPeriod> out = new ArrayList<>();
            JsonArray arr = e.getAsJsonArray();
            for (int i = 0; i < arr.size(); i++) {
                String where = key + "[" + i + "]";
                JsonElement p = arr.get(i);
                if (!p.isJsonObject()) {
                    error(where, "tem de ser um objeto {\"de\":..., \"ate\":...}; ignorado.");
                    continue;
                }
                JsonObject o = p.getAsJsonObject();
                Integer start = time(o.get("de"));
                Integer end = time(o.get("ate"));
                if (start == null || end == null || start.equals(end)) {
                    error(where, "\"de\" e \"ate\" têm de ser horas diferentes no formato HH:MM; ignorado.");
                    continue;
                }
                boolean[] days = days(o.get("dias"));
                if (days == null) {
                    error(where, "\"dias\" tem de ser \"todos\" ou uma lista como [\"seg\",\"sex\"]; ignorado.");
                    continue;
                }
                out.add(new OffPeriod(start, end, days));
            }
            return out;
        }

        private static Integer time(JsonElement e) {
            if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
            Matcher m = TIME.matcher(e.getAsString().trim());
            if (!m.matches()) return null;
            return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
        }

        private static boolean[] days(JsonElement e) {
            if (e == null || e.isJsonNull()) return OffPeriod.allDays();
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()
                    && e.getAsString().trim().equalsIgnoreCase("todos")) {
                return OffPeriod.allDays();
            }
            if (!e.isJsonArray() || e.getAsJsonArray().size() == 0) return null;
            boolean[] d = new boolean[8];
            for (JsonElement x : e.getAsJsonArray()) {
                if (!x.isJsonPrimitive() || !x.getAsJsonPrimitive().isString()) return null;
                String name = x.getAsString().trim().toLowerCase(Locale.ROOT).replace('á', 'a');
                int idx = DAY_NAMES.indexOf(name);
                if (idx < 0) return null;
                d[idx + 1] = true;
            }
            return d;
        }

        private static Integer asInt(JsonElement e) {
            if (e == null || !e.isJsonPrimitive()) return null;
            JsonPrimitive p = e.getAsJsonPrimitive();
            if (!p.isNumber()) return null;
            double v = p.getAsDouble();
            if (v != Math.rint(v) || Math.abs(v) > Integer.MAX_VALUE) return null;
            return (int) v;
        }
    }
}
