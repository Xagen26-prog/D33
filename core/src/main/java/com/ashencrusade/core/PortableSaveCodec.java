package com.ashencrusade.core;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.LinkedHashMap;
import java.util.zip.CRC32;

/**
 * Versioned, platform-neutral campaign save envelope for Android and desktop.
 * Values remain strings so each platform can preserve its native field types.
 */
public final class PortableSaveCodec {
    private static final String HEADER = "ASHEN-CRUSADE-SAVE\t1";
    private static final int MAX_BYTES = 1_048_576;
    private static final int MAX_ENTRIES = 512;
    private static final int MAX_KEY_LENGTH = 128;
    private static final int MAX_VALUE_LENGTH = 8192;

    private PortableSaveCodec() { }

    public static String encode(Map<String, String> values) {
        if (values == null || values.isEmpty() || values.size() > MAX_ENTRIES) {
            throw new IllegalArgumentException("Invalid save entry count");
        }
        TreeMap<String, String> sorted = new TreeMap<String, String>();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || key.isEmpty() || key.length() > MAX_KEY_LENGTH
                    || value == null || value.length() > MAX_VALUE_LENGTH
                    || sorted.put(key, value) != null) {
                throw new IllegalArgumentException("Invalid save entry");
            }
        }
        StringBuilder body = new StringBuilder(HEADER).append('\n');
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            body.append(toHex(entry.getKey()))
                    .append('\t')
                    .append(toHex(entry.getValue()))
                    .append('\n');
        }
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Save is too large");
        CRC32 crc = new CRC32();
        crc.update(bytes);
        return body.append("CRC32\t")
                .append(String.format(java.util.Locale.ROOT, "%08x", crc.getValue()))
                .toString();
    }

    public static Map<String, String> decode(String encoded) {
        if (encoded == null || encoded.isEmpty()
                || encoded.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("Invalid save size");
        }
        String[] lines = encoded.split("\\n", -1);
        if (lines.length < 3 || !HEADER.equals(lines[0])) {
            throw new IllegalArgumentException("Unsupported save format");
        }
        String footer = lines[lines.length - 1];
        if (!footer.matches("CRC32\\t[0-9a-fA-F]{8}")) {
            throw new IllegalArgumentException("Missing save checksum");
        }
        int footerStart = encoded.lastIndexOf("CRC32\\t");
        if (footerStart < 0 || footerStart == 0 || encoded.charAt(footerStart - 1) != '\n') {
            throw new IllegalArgumentException("Malformed save footer");
        }
        String body = encoded.substring(0, footerStart);
        CRC32 crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        long expected = Long.parseLong(footer.substring(6), 16);
        if (crc.getValue() != expected) throw new IllegalArgumentException("Save checksum mismatch");

        String[] bodyLines = body.split("\\n");
        if (bodyLines.length < 2 || bodyLines.length - 1 > MAX_ENTRIES) {
            throw new IllegalArgumentException("Invalid save entry count");
        }
        Map<String, String> result = new LinkedHashMap<String, String>();
        for (int i = 1; i < bodyLines.length; i++) {
            String[] pair = bodyLines[i].split("\\t", -1);
            if (pair.length != 2) throw new IllegalArgumentException("Malformed save entry");
            try {
                String key = fromHex(pair[0]);
                String value = fromHex(pair[1]);
                if (key.isEmpty() || key.length() > MAX_KEY_LENGTH
                        || value.length() > MAX_VALUE_LENGTH || result.containsKey(key)) {
                    throw new IllegalArgumentException("Invalid or duplicate save key");
                }
                result.put(key, value);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Malformed save entry", ex);
            }
        }
        if (result.isEmpty()) throw new IllegalArgumentException("Empty save");
        return result;
    }

    private static String toHex(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        char[] digits = "0123456789abcdef".toCharArray();
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte item : bytes) {
            int valueByte = item & 0xff;
            out.append(digits[valueByte >>> 4]).append(digits[valueByte & 0x0f]);
        }
        return out.toString();
    }

    private static String fromHex(String value) {
        if ((value.length() & 1) != 0) throw new IllegalArgumentException("Invalid hex value");
        byte[] bytes = new byte[value.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int high = Character.digit(value.charAt(i * 2), 16);
            int low = Character.digit(value.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) throw new IllegalArgumentException("Invalid hex value");
            bytes[i] = (byte) ((high << 4) | low);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

}
