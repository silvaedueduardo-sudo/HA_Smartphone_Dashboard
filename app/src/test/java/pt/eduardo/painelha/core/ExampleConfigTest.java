package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** O exemplo do manual (docs/config.example.json) tem de ser lido sem erros. */
public class ExampleConfigTest {
    @Test
    public void exampleParsesWithoutErrors() throws Exception {
        File f = new File("docs/config.example.json");
        if (!f.exists()) f = new File("../docs/config.example.json");
        String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        ParseResult r = ConfigParser.parse(json, "ZTE BLADE A512");
        assertTrue(r.ok());
        assertEquals("[]", r.errors().toString());
        assertEquals(new int[][] {{0, 8}, {100, 45}, {1000, 100}}.length, r.config().brilhoCurva().length);
    }
}
