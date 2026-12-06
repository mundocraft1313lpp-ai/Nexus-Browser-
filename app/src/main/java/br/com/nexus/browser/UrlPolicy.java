package br.com.nexus.browser;

import java.net.URI;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.Locale;
import java.util.Set;

/** Pure Java URL and host policy; exercised by the CI smoke tests. */
final class UrlPolicy {
    static final String HOME = "https://www.google.com.br/";
    private UrlPolicy() {}
    static String normalizeHost(String host) {
        if (host == null) return "";
        String h = host.toLowerCase(Locale.ROOT);
        while (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        return h;
    }
    static boolean blocked(String host, Set<String> domains) {
        String h = normalizeHost(host);
        while (!h.isEmpty()) {
            if (domains.contains(h)) return true;
            int dot = h.indexOf('.');
            if (dot < 0) break;
            h = h.substring(dot + 1);
        }
        return false;
    }
    static boolean https(String url) {
        try {
            URI u = new URI(url);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null && u.getUserInfo() == null;
        } catch (Exception e) { return false; }
    }
    static String address(String input) {
        String s = input == null ? "" : input.trim();
        if (s.isEmpty()) return HOME;
        if (s.regionMatches(true, 0, "http://", 0, 7)) s = "https://" + s.substring(7);
        if (s.regionMatches(true, 0, "https://", 0, 8)) return https(s) ? s : null;
        if (!s.matches(".*\\s.*")) {
            if (s.contains("://")) return null;
            String candidate = "https://" + s;
            try {
                URI u = new URI(candidate);
                String h = u.getHost();
                if (h != null && u.getUserInfo() == null && (h.contains(".") || h.equals("localhost"))) return candidate;
            } catch (Exception ignored) { }
            if (s.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) return null;
        }
        try { return "https://www.google.com.br/search?q=" + URLEncoder.encode(s, "UTF-8"); }
        catch (UnsupportedEncodingException e) { throw new AssertionError(e); }
    }
}
