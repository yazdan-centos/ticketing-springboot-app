package org.mapnaom.ticketingspringbootapp.service.impl;

import java.nio.file.Files;
import org.mapnaom.ticketingspringbootapp.config.StoragePaths;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mapnaom.ticketingspringbootapp.entity.Contract;
import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class ContractScanStorageTests {
    @TempDir Path directory;

    @Test
    void preservesCommittedScanAndCleansUpFailedReplacement() throws Exception {
        var storage = new ContractScanStorage(new StoragePaths(directory.resolve("storage.xml").toString(), directory.toString()));
        var contract = new Contract();
        contract.setCode("AB/123");
        contract.setId(8L);
        var customer = new Customer();
        customer.setId(17L);
        contract.setCustomer(customer);
        contract.setStartDate(LocalDate.parse("2026-01-01"));
        contract.setEndDate(LocalDate.parse("2026-12-31"));
        var output = new java.io.ByteArrayOutputStream();
        try (var document = new org.apache.pdfbox.pdmodel.PDDocument()) {
            document.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            document.save(output);
        }
        byte[] pdf = output.toByteArray();
        var scan = new MockMultipartFile("scan", "../../x.PDF", "application/pdf", pdf);
        TransactionSynchronizationManager.initSynchronization();
        try {
            String first = storage.store(contract, scan);
            assertTrue(first.startsWith("contract_AB-123_id-8_customer-17_2026-01-01_2026-12-31_"));
            assertTrue(first.endsWith(".pdf"));
            output.reset();
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2, 1), "jpeg", output);
            byte[] jpg = output.toByteArray();
            String second = storage.store(contract, new MockMultipartFile("scan", "a.jpg", "image/jpeg", jpg));
            assertEquals(jpg.length, Files.size(directory.resolve(second)));
            var callbacks = TransactionSynchronizationManager.getSynchronizations();
            callbacks.get(0).afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            callbacks.get(1).afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            assertFalse(Files.exists(directory.resolve(second)));
            assertArrayEquals(pdf, storage.load(first).getContentAsByteArray());
            assertThrows(ResponseStatusException.class, () -> storage.load(second));
            assertThrows(ResponseStatusException.class, () -> storage.load(null));
            assertThrows(ResponseStatusException.class, () -> storage.load("../" + first));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void rejectsOversizeAndDisguisedFiles() throws Exception {
        var storage = new ContractScanStorage(new StoragePaths(directory.resolve("storage.xml").toString(), directory.toString()));
        for (var file : new MockMultipartFile[]{
                new MockMultipartFile("scan", "a.jpg", "image/jpeg", "%PDF-1.7\n%%EOF".getBytes()),
                new MockMultipartFile("scan", "a.pdf", "application/pdf", "%PDF-1.7\n%%EOF".getBytes()),
                new MockMultipartFile("scan", "a.jpg", "image/jpeg", new byte[]{-1,-40,-1,-1,-39}),
                new MockMultipartFile("scan", "a.pdf", "application/pdf", new byte[0]),
                new MockMultipartFile("scan", "a.pdf", "application/pdf", new byte[10 * 1024 * 1024 + 1])}) {
            assertThrows(ResponseStatusException.class, () -> storage.store(new Contract(), file));
        }
    }
}
