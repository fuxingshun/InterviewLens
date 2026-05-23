package com.interviewlens.parser;

import java.io.IOException;
import java.nio.file.Path;

public interface DocumentTextExtractor {

    String extract(Path path) throws IOException;
}
