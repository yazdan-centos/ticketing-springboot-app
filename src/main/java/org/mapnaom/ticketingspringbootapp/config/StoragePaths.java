package org.mapnaom.ticketingspringbootapp.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.xml.sax.SAXException;

@Component
public class StoragePaths {
    private final Path root;
    private final Path scans;

    public StoragePaths(@Value("${app.storage-config:./storage.xml}") String config,
                        @Value("${app.contract-scan-dir:}") String scanOverride) throws IOException {
        Path xml = Path.of(config).toAbsolutePath().normalize();
        String location = Files.notExists(xml) ? "" : readRoot(xml);
        root = location.isBlank() ? Path.of("uploads").toAbsolutePath().normalize()
                : xml.resolveSibling(location).normalize();
        scans = scanOverride.isBlank() ? root.resolve("contract-scans")
                : Path.of(scanOverride).toAbsolutePath().normalize();
    }

    private static String readRoot(Path xml) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var document = factory.newDocumentBuilder().parse(xml.toFile());
            var element = document.getDocumentElement();
            var roots = element.getElementsByTagName("root");
            if (!"storage".equals(element.getTagName()) || roots.getLength() > 1) {
                throw new IOException("Expected <storage> with a single <root> in " + xml);
            }
            return roots.getLength() == 0 ? "" : roots.item(0).getTextContent().strip();
        } catch (ParserConfigurationException | SAXException ex) {
            throw new IOException("Cannot read storage configuration " + xml, ex);
        }
    }

    public Path attachments() {
        return root.resolve("ticket-attachments");
    }

    public Path scans() {
        return scans;
    }
}
