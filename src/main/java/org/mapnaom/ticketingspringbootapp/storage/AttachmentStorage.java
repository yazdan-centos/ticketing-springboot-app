package org.mapnaom.ticketingspringbootapp.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.mapnaom.ticketingspringbootapp.config.StoragePaths;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Component
@Slf4j
public class AttachmentStorage {
    private final Path directory;

    public AttachmentStorage(StoragePaths paths) {
        directory = paths.attachments();
    }

    public UUID store(MultipartFile upload) {
        UUID key = UUID.randomUUID();
        try (var input = upload.getInputStream()) {
            write(key, input);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) remove(key);
                }
            });
            return key;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public void write(UUID key, InputStream input) throws IOException {
        Files.createDirectories(directory);
        Path path = directory.resolve(key.toString());
        var channel = FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try (channel) {
            input.transferTo(Channels.newOutputStream(channel));
            channel.force(true);
        } catch (IOException failure) {
            remove(key);
            throw failure;
        }
    }

    public Optional<FileSystemResource> load(UUID key) {
        Path path = directory.resolve(key.toString());
        return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.isReadable(path)
                ? Optional.of(new FileSystemResource(path)) : Optional.empty();
    }

    private void remove(UUID key) {
        try {
            Files.deleteIfExists(directory.resolve(key.toString()));
        } catch (IOException ex) {
            log.warn("Cannot remove attachment {}", key, ex);
        }
    }
}
