package dev.sleep.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class SafeZipExtractorTest {
    @TempDir Path temp;

    @Test
    void extractsNormalFile() throws Exception {
        Path zip = createZip("folder/file.txt", "sleep");
        Path out = temp.resolve("out");
        new SafeZipExtractor().extract(zip, out, new SafeZipExtractor.Limits(10, 1024, 4096), Set.of());
        assertEquals("sleep", Files.readString(out.resolve("folder/file.txt")));
    }

    @Test
    void rejectsZipSlip() throws Exception {
        Path zip = createZip("../escape.txt", "bad");
        assertThrows(IOException.class, () -> new SafeZipExtractor().extract(
                zip, temp.resolve("out2"), new SafeZipExtractor.Limits(10, 1024, 4096), Set.of()));
    }

    private Path createZip(String name, String content) throws Exception {
        Path zip = Files.createTempFile(temp, "archive", ".zip");
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(zip))) {
            output.putNextEntry(new ZipEntry(name));
            output.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            output.closeEntry();
        }
        return zip;
    }
}
