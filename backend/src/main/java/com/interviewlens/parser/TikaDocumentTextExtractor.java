package com.interviewlens.parser;

import java.io.IOException;
import java.nio.file.Path;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Component;

@Component
public class TikaDocumentTextExtractor implements DocumentTextExtractor {

    private static final int MAX_TEXT_LENGTH = 100_000;

    private final Tika tika;

    public TikaDocumentTextExtractor() {
        this.tika = new Tika();
        this.tika.setMaxStringLength(MAX_TEXT_LENGTH);
    }

    @Override
    public String extract(Path path) throws IOException {
        try {
            return tika.parseToString(path);
        } catch (TikaException exception) {
            throw new IOException("Failed to extract document text", exception);
        }
    }
}
