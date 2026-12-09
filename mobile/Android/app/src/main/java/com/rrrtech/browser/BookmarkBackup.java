package com.rrrtech.browser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Nexus-only, versioned bookmark export. Never fetches or executes imported URLs. */
final class BookmarkBackup {
    static final String HEADER = "NEXUS-BOOKMARKS-1";
    static final int MAX_BOOKMARKS = 300;
    private static final int MAX_URL_BYTES = 2048;
    private static final int MAX_FILE_BYTES = 640 * 1024;

    static boolean allowed(String value) {
        if (value == null || value.isEmpty() || value.length() > MAX_URL_BYTES
                || value.getBytes(StandardCharsets.UTF_8).length > MAX_URL_BYTES) return false;
        try {
            URI url = new URI(value);
            return "https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null
                    && url.getRawUserInfo() == null && url.getPort() <= 65535;
        } catch (java.net.URISyntaxException e) {
            return false;
        }
    }

    static byte[] encode(Collection<String> urls) {
        StringBuilder output = new StringBuilder(HEADER).append('\n');
        Set<String> seen = new LinkedHashSet<>();
        for (String url : urls) {
            if (seen.size() == MAX_BOOKMARKS) break;
            if (allowed(url) && seen.add(url)) output.append(url).append('\n');
        }
        return output.toString().getBytes(StandardCharsets.UTF_8);
    }

    static List<String> decode(InputStream stream) throws IOException {
        if (stream == null) throw new IOException("No file was opened");
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = stream.read(buffer)) != -1;) {
            if (n <= 0 || data.size() > MAX_FILE_BYTES - n) throw new IOException("Invalid backup size");
            data.write(buffer, 0, n);
        }
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data.toByteArray())).toString();
        String[] lines = text.split("\\r?\\n", -1);
        if (!HEADER.equals(lines[0]) || lines.length > MAX_BOOKMARKS + 2)
            throw new IOException("Invalid Nexus backup header or bookmark count");
        Set<String> urls = new LinkedHashSet<>();
        for (int i = 1; i < lines.length; i++) {
            if (i == lines.length - 1 && lines[i].isEmpty()) break;
            if (!allowed(lines[i])) throw new IOException("Invalid HTTPS bookmark");
            urls.add(lines[i]);
        }
        return new ArrayList<>(urls);
    }

    static List<String> merge(List<String> existing, List<String> imported) {
        List<String> merged = new ArrayList<>(existing);
        Set<String> seen = new LinkedHashSet<>(existing);
        for (String url : imported) {
            if (merged.size() >= MAX_BOOKMARKS) break;
            if (allowed(url) && seen.add(url)) merged.add(url);
        }
        return merged;
    }
}
