package pt.eduardo.painelha.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ConfigParserTest {

    private static final int[][] DEFAULT_CURVE = {{0, 5}, {10, 15}, {100, 40}, {500, 80}, {2000, 100}};

    @Test
    public void emptyObjectGivesDefaults() {
        ParseResult r = ConfigParser.parse("{}", "X");
        assertTrue(r.ok());
        Config c = r.config();
        assertEquals("http://192.168.1.134:8123/lovelace/painel", c.url());
        assertArrayEquals(DEFAULT_CURVE, c.brilhoCurva());
        OffPeriod p = c.periodos().get(0);
        assertEquals(1410, p.startMinute());
        assertEquals(420, p.endMinute());
        for (int d = 1; d <= 7; d++) {
            assertTrue("dia " + d, p.hasDay(d));
        }
        assertEquals(60, c.releituraSegundos());
    }

    @Test
    public void invalidJsonIsNotOk() {
        ParseResult r = ConfigParser.parse("{oops", "X");
        assertFalse(r.ok());
        assertFalse(r.errors().isEmpty());
        assertEquals(Config.defaults(), r.config());
    }

    @Test
    public void emptyBodyIsNotOk() {
        ParseResult r = ConfigParser.parse("", "X");
        assertFalse(r.ok());
        assertEquals(Config.defaults(), r.config());
    }

    @Test
    public void wrongTypeFallsBackPerField() {
        ParseResult r = ConfigParser.parse("{\"recarregar_horas\":\"muitas\",\"pin\":\"9999\"}", "X");
        assertTrue(r.ok());
        assertEquals(12, r.config().recarregarHoras());
        assertEquals("9999", r.config().pin());
        assertEquals(1, r.errors().size());
        assertTrue(r.errors().get(0).contains("recarregar_horas"));
    }

    @Test
    public void deviceOverrideDeepMerges() {
        String json = "{\"brilho\":{\"fixo\":70},"
                + "\"dispositivos\":{\"ZTE BLADE A512\":{\"brilho\":{\"curva\":[[0,8],[1000,100]]}}}}";
        Config zte = ConfigParser.parse(json, "ZTE BLADE A512").config();
        assertArrayEquals(new int[][] {{0, 8}, {1000, 100}}, zte.brilhoCurva());
        assertEquals(70, zte.brilhoFixo());

        Config j5 = ConfigParser.parse(json, "SM-J510FN").config();
        assertArrayEquals(DEFAULT_CURVE, j5.brilhoCurva());
        assertEquals(70, j5.brilhoFixo());
    }

    @Test
    public void screenAndThemeModes() {
        Config c = ConfigParser.parse("{\"ecra\":\"desligado\",\"tema\":\"auto\"}", "X").config();
        assertEquals(ScreenMode.OFF, c.ecra());
        assertEquals(ThemeMode.AUTO, c.tema());

        ParseResult unknown = ConfigParser.parse("{\"ecra\":\"talvez\"}", "X");
        assertEquals(ScreenMode.AUTO, unknown.config().ecra());
        assertEquals(1, unknown.errors().size());
    }

    @Test
    public void newScreenFields() {
        Config d = ConfigParser.parse("{}", "X").config();
        assertEquals(0, d.apagarAposSegundos());
        assertEquals(ProximityMode.WAVE, d.proximidadeModo());
        assertFalse(d.proximidadeAtivo());

        Config c = ConfigParser.parse(
                "{\"apagar_apos_segundos\":30,\"proximidade\":{\"ativo\":true,\"modo\":\"tapado\"}}", "X").config();
        assertEquals(30, c.apagarAposSegundos());
        assertEquals(ProximityMode.COVER, c.proximidadeModo());
        assertTrue(c.proximidadeAtivo());

        ParseResult negative = ConfigParser.parse("{\"apagar_apos_segundos\":-5}", "X");
        assertEquals(0, negative.config().apagarAposSegundos());
        assertEquals(1, negative.errors().size());
    }

    @Test
    public void motionSettings() {
        Config d = ConfigParser.parse("{}", "X").config();
        assertEquals(false, d.movimentoAtivo());
        assertEquals(MotionSensitivity.MEDIUM, d.movimentoSensibilidade());
        Config c = ConfigParser.parse("{\"movimento\":{\"ativo\":true,\"sensibilidade\":\"alta\"}}", "X").config();
        assertEquals(true, c.movimentoAtivo());
        assertEquals(MotionSensitivity.HIGH, c.movimentoSensibilidade());
        ParseResult bad = ConfigParser.parse("{\"movimento\":{\"sensibilidade\":\"muita\"}}", "X");
        assertEquals(MotionSensitivity.MEDIUM, bad.config().movimentoSensibilidade());
        assertEquals(1, bad.errors().size());
    }

    @Test
    public void batteryPanelCloseSeconds() {
        assertEquals(15, ConfigParser.parse("{}", "X").config().bateriaFecharAposSegundos());
        assertEquals(30, ConfigParser.parse("{\"bateria\":{\"fechar_apos_segundos\":30}}", "X")
                .config().bateriaFecharAposSegundos());
        ParseResult tooSmall = ConfigParser.parse("{\"bateria\":{\"fechar_apos_segundos\":1}}", "X");
        assertEquals(15, tooSmall.config().bateriaFecharAposSegundos());
        assertEquals(1, tooSmall.errors().size());
    }

    @Test
    public void localOverridesWinOverFileAndDevice() {
        String file = "{\"apagar_apos_segundos\":60,\"proximidade\":{\"ativo\":false},"
                + "\"dispositivos\":{\"ZTE BLADE A512\":{\"apagar_apos_segundos\":90}}}";
        String local = "{\"apagar_apos_segundos\":15,\"proximidade\":{\"ativo\":true,\"modo\":\"tapado\"}}";
        Config c = ConfigParser.parse(file, "ZTE BLADE A512", local).config();
        assertEquals(15, c.apagarAposSegundos());
        assertTrue(c.proximidadeAtivo());
        assertEquals(ProximityMode.COVER, c.proximidadeModo());
    }

    @Test
    public void localOverridePartialKeepsFileValues() {
        String file = "{\"proximidade\":{\"ativo\":true,\"modo\":\"tapado\"},\"pin\":\"4321\"}";
        Config c = ConfigParser.parse(file, "X", "{\"proximidade\":{\"modo\":\"acenar\"}}").config();
        assertTrue(c.proximidadeAtivo());
        assertEquals(ProximityMode.WAVE, c.proximidadeModo());
        assertEquals("4321", c.pin());
    }

    @Test
    public void brokenLocalOverridesAreIgnored() {
        ParseResult r = ConfigParser.parse("{\"apagar_apos_segundos\":60}", "X", "{nope");
        assertTrue(r.ok());
        assertEquals(60, r.config().apagarAposSegundos());
        assertEquals(1, r.errors().size());
    }

    @Test
    public void brokenFileStaysNotOkWithLocalOverrides() {
        ParseResult r = ConfigParser.parse("{oops", "X", "{\"apagar_apos_segundos\":20}");
        assertFalse(r.ok());
    }

    @Test
    public void daysList() {
        Config c = ConfigParser.parse(
                "{\"horario\":{\"desligado\":[{\"de\":\"23:30\",\"ate\":\"07:00\",\"dias\":[\"sab\",\"dom\"]}]}}",
                "X").config();
        OffPeriod p = c.periodos().get(0);
        for (int d = 1; d <= 5; d++) {
            assertFalse("dia " + d, p.hasDay(d));
        }
        assertTrue(p.hasDay(6));
        assertTrue(p.hasDay(7));

        Config all = ConfigParser.parse(
                "{\"horario\":{\"desligado\":[{\"de\":\"23:30\",\"ate\":\"07:00\",\"dias\":\"todos\"}]}}",
                "X").config();
        for (int d = 1; d <= 7; d++) {
            assertTrue(all.periodos().get(0).hasDay(d));
        }
    }

    @Test
    public void badTimeRejected() {
        ParseResult r = ConfigParser.parse(
                "{\"horario\":{\"desligado\":[{\"de\":\"25:00\",\"ate\":\"07:00\"},"
                        + "{\"de\":\"13:00\",\"ate\":\"15:00\"}]}}",
                "X");
        assertEquals(1, r.config().periodos().size());
        assertEquals(780, r.config().periodos().get(0).startMinute());
        assertEquals(1, r.errors().size());
    }

    @Test
    public void curveValidation() {
        ParseResult unsorted = ConfigParser.parse("{\"brilho\":{\"curva\":[[100,40],[10,15]]}}", "X");
        assertArrayEquals(DEFAULT_CURVE, unsorted.config().brilhoCurva());
        assertEquals(1, unsorted.errors().size());

        ParseResult outOfRange = ConfigParser.parse("{\"brilho\":{\"curva\":[[0,5],[100,140]]}}", "X");
        assertArrayEquals(DEFAULT_CURVE, outOfRange.config().brilhoCurva());
        assertEquals(1, outOfRange.errors().size());
    }
}
