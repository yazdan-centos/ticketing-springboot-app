package org.mapnaom.ticketingspringbootapp.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class StoragePathsTests {
    @TempDir Path temp;

    @Test
    void missingOrBlankLocationUsesWorkingDirectory() throws IOException {
        var xml = temp.resolve("storage.xml");
        Path root = Path.of("uploads").toAbsolutePath();
        assertEquals(root.resolve("ticket-attachments"), new StoragePaths(xml.toString(), "").attachments());
        Files.writeString(xml, "<storage><root> </root></storage>");
        assertEquals(root.resolve("contract-scans"), new StoragePaths(xml.toString(), "").scans());
    }

    @Test
    void relativePathsResolveBesideXmlAndExistingScanOverrideStillWorks() throws IOException {
        var xml = temp.resolve("storage.xml");
        Files.writeString(xml, "<storage><root>my data</root></storage>");
        var paths = new StoragePaths(xml.toString(), "");
        assertEquals(temp.resolve("my data/contract-scans"), paths.scans());
        assertEquals(temp.resolve("my data/ticket-attachments"), paths.attachments());
        assertEquals(temp, new StoragePaths(xml.toString(), temp.toString()).scans());
        Files.writeString(xml, "<storage><root>" + temp + "</root></storage>");
        assertEquals(temp.resolve("contract-scans"), new StoragePaths(xml.toString(), "").scans());
    }

    @Test
    void rejectsExternalEntities() throws IOException {
        var xml = temp.resolve("storage.xml");
        Files.writeString(xml, "<!DOCTYPE storage [<!ENTITY file SYSTEM 'file:///missing'>]>"
                + "<storage><root>&file;</root></storage>");
        assertThrows(IOException.class, () -> new StoragePaths(xml.toString(), ""));
    }
}
