package com.interviewlens.common.util;

import org.springframework.util.StringUtils;

public final class ReferenceAnswerTextSanitizer {

    private ReferenceAnswerTextSanitizer() {
    }

    public static String directAnswer(String value) {
        return answerField(value, "directAnswer");
    }

    public static String detailAnswer(String value) {
        return answerField(value, "detailAnswer");
    }

    public static String projectRelation(String value) {
        return answerField(value, "projectRelation");
    }

    public static String caveats(String value) {
        return answerField(value, "caveats");
    }

    private static String answerField(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String cleaned = cleanGeneratedText(value);
        String decoded = decodeJsonStringShell(cleaned);
        String extracted = extractJsonStringField(decoded, fieldName);
        if (StringUtils.hasText(extracted)) {
            return extracted.trim();
        }
        if (looksLikeJsonObject(decoded)) {
            return "";
        }
        return removeTruncationMarker(decoded).trim();
    }

    private static String cleanGeneratedText(String value) {
        String cleaned = value.trim();
        if (cleaned.startsWith("```")) {
            int firstLineEnd = cleaned.indexOf('\n');
            int lastFence = cleaned.lastIndexOf("```");
            if (firstLineEnd >= 0 && lastFence > firstLineEnd) {
                cleaned = cleaned.substring(firstLineEnd + 1, lastFence).trim();
            }
        }
        return cleaned
                .replaceFirst("^参考答案[:：]\\s*", "")
                .replaceFirst("^答案[:：]\\s*", "")
                .trim();
    }

    private static String decodeJsonStringShell(String value) {
        String decoded = value.trim();
        if (decoded.length() >= 2 && decoded.startsWith("\"") && decoded.endsWith("\"")) {
            decoded = decoded.substring(1, decoded.length() - 1);
        }
        return decoded
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .trim();
    }

    private static String extractJsonStringField(String value, String fieldName) {
        String key = "\"" + fieldName + "\"";
        int fieldIndex = value.indexOf(key);
        if (fieldIndex < 0) {
            return "";
        }
        int colon = value.indexOf(':', fieldIndex + key.length());
        if (colon < 0) {
            return "";
        }
        int valueStart = value.indexOf('"', colon + 1);
        if (valueStart < 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        boolean escaping = false;
        for (int i = valueStart + 1; i < value.length(); i++) {
            char current = value.charAt(i);
            if (escaping) {
                appendEscaped(builder, current);
                escaping = false;
                continue;
            }
            if (current == '\\') {
                escaping = true;
                continue;
            }
            if (current == '"') {
                break;
            }
            builder.append(current);
        }
        return builder.toString();
    }

    private static void appendEscaped(StringBuilder builder, char current) {
        switch (current) {
            case 'n' -> builder.append('\n');
            case 'r' -> builder.append('\r');
            case 't' -> builder.append('\t');
            default -> builder.append(current);
        }
    }

    private static boolean looksLikeJsonObject(String value) {
        String trimmed = value.trim();
        return trimmed.startsWith("{") && trimmed.endsWith("}");
    }

    private static String removeTruncationMarker(String value) {
        return value
                .replace("\n[内容已截断]", "")
                .replace("[内容已截断]", "")
                .trim();
    }
}
