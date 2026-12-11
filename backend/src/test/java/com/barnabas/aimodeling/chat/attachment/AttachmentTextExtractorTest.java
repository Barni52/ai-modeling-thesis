package com.barnabas.aimodeling.chat.attachment;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AttachmentTextExtractorTest {

    private final AttachmentTextExtractor extractor = new AttachmentTextExtractor(200000, 300);

    @Test
    void returnsEmptyWhenThereAreNoAttachments() {
        assertThat(extractor.extractToContext(List.of())).isEmpty();
    }

    @Test
    void extractsPlainTextViaTikaAndWrapsItWithFileMarkers() {
        byte[] bytes = "Merlin configures products".getBytes(StandardCharsets.UTF_8);

        String context = extractor.extractToContext(List.of(
                new AttachmentTextExtractor.NamedAttachment("notes.txt", "text/plain", bytes)));

        assertThat(context)
                .startsWith(AttachmentContextMarkers.HEADER)
                .contains("--- BEGIN FILE: notes.txt ---")
                .contains("Merlin configures products")
                .contains("--- END FILE: notes.txt ---");
    }
}
