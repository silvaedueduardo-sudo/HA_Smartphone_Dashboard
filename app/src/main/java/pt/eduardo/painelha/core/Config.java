package pt.eduardo.painelha.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Configuração da app, já validada. Imutável. Valores por defeito: desenho §6.2. */
public final class Config {

    static final String DEFAULT_URL = "http://192.168.1.134:8123/lovelace/painel";
    static final int[][] DEFAULT_CURVE = {{0, 5}, {10, 15}, {100, 40}, {500, 80}, {2000, 100}};

    String url = DEFAULT_URL;
    ScreenMode ecra = ScreenMode.AUTO;
    ThemeMode tema = ThemeMode.DARK;
    int recarregarHoras = 12;
    boolean brilhoAutomatico = true;
    int[][] brilhoCurva = copy(DEFAULT_CURVE);
    int brilhoFixo = 60;
    boolean horarioAtivo = true;
    List<OffPeriod> periodos = new ArrayList<>(Collections.singletonList(
            new OffPeriod(23 * 60 + 30, 7 * 60, OffPeriod.allDays())));
    int acordarToqueMinutos = 2;
    boolean antiQueimaAtivo = true;
    int antiQueimaPixeis = 8;
    int antiQueimaMinutos = 2;
    boolean proximidadeAtivo = false;
    ProximityMode proximidadeModo = ProximityMode.WAVE;
    boolean movimentoAtivo = false;
    MotionSensitivity movimentoSensibilidade = MotionSensitivity.MEDIUM;
    int apagarAposSegundos = 0;
    int bateriaFecharAposSegundos = 15;
    String pin = "1234";
    int releituraSegundos = 60;

    Config() {}

    public static Config defaults() {
        return new Config();
    }

    public String url() { return url; }
    public ScreenMode ecra() { return ecra; }
    public ThemeMode tema() { return tema; }
    public int recarregarHoras() { return recarregarHoras; }
    public boolean brilhoAutomatico() { return brilhoAutomatico; }
    public int[][] brilhoCurva() { return copy(brilhoCurva); }
    public int brilhoFixo() { return brilhoFixo; }
    public boolean horarioAtivo() { return horarioAtivo; }
    public List<OffPeriod> periodos() { return Collections.unmodifiableList(periodos); }
    public int acordarToqueMinutos() { return acordarToqueMinutos; }
    public boolean antiQueimaAtivo() { return antiQueimaAtivo; }
    public int antiQueimaPixeis() { return antiQueimaPixeis; }
    public int antiQueimaMinutos() { return antiQueimaMinutos; }
    public boolean proximidadeAtivo() { return proximidadeAtivo; }
    public ProximityMode proximidadeModo() { return proximidadeModo; }
    /** Liga o ecrã quando a câmara da frente vê movimento. */
    public boolean movimentoAtivo() { return movimentoAtivo; }
    public MotionSensitivity movimentoSensibilidade() { return movimentoSensibilidade; }
    /** Segundos sem toques até apagar o ecrã; 0 = nunca (sempre ligado). */
    public int apagarAposSegundos() { return apagarAposSegundos; }
    /** Segundos até o painel da bateria fechar sozinho. */
    public int bateriaFecharAposSegundos() { return bateriaFecharAposSegundos; }
    public String pin() { return pin; }
    public int releituraSegundos() { return releituraSegundos; }

    static int[][] copy(int[][] src) {
        int[][] out = new int[src.length][];
        for (int i = 0; i < src.length; i++) {
            out[i] = src[i].clone();
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Config)) return false;
        Config c = (Config) o;
        return url.equals(c.url) && ecra == c.ecra && tema == c.tema
                && recarregarHoras == c.recarregarHoras && brilhoAutomatico == c.brilhoAutomatico
                && Arrays.deepEquals(brilhoCurva, c.brilhoCurva) && brilhoFixo == c.brilhoFixo
                && horarioAtivo == c.horarioAtivo && periodos.equals(c.periodos)
                && acordarToqueMinutos == c.acordarToqueMinutos && antiQueimaAtivo == c.antiQueimaAtivo
                && antiQueimaPixeis == c.antiQueimaPixeis && antiQueimaMinutos == c.antiQueimaMinutos
                && proximidadeAtivo == c.proximidadeAtivo && proximidadeModo == c.proximidadeModo
                && movimentoAtivo == c.movimentoAtivo && movimentoSensibilidade == c.movimentoSensibilidade
                && apagarAposSegundos == c.apagarAposSegundos
                && bateriaFecharAposSegundos == c.bateriaFecharAposSegundos
                && pin.equals(c.pin) && releituraSegundos == c.releituraSegundos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(url, ecra, tema, recarregarHoras, brilhoFixo, periodos, pin);
    }
}
