package kr.weathermood.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class UpdateTest {
    @Test
    public void sha256OfFile() throws Exception {
        File f = File.createTempFile("upd", ".bin");
        Files.write(f.toPath(), "abc".getBytes(StandardCharsets.UTF_8));
        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                UpdateManager.sha256(f));
        f.delete();
    }
}
