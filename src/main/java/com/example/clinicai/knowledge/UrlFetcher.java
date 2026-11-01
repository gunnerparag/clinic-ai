package com.example.clinicai.knowledge;

import com.example.clinicai.config.AppProperties;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * Fetches a web page for curator review. SSRF protections: scheme + host allowlist, private/loopback
 * address rejection, no redirects, size and time limits. Note: a determined DNS-rebinding attacker could
 * still race the resolution; for hostile environments fetch through an egress proxy that enforces the same rules.
 */
@Component
public class UrlFetcher {

    public record Fetched(String title, String text) {}

    private final List<String> allowedHosts;
    private final int maxBytes;

    public UrlFetcher(AppProperties props) {
        this.allowedHosts = props.knowledge().allowedHosts().stream().map(h -> h.toLowerCase(Locale.ROOT)).toList();
        this.maxBytes = props.knowledge().maxUrlBytes();
    }

    public void validate(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid URL");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") && !scheme.equals("http")) throw new IllegalArgumentException("only http(s) URLs are allowed");
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (host.isEmpty() || !allowedHosts.contains(host))
            throw new IllegalArgumentException("host is not on the allowlist (app.knowledge.allowed-hosts)");
        try {
            for (InetAddress a : InetAddress.getAllByName(host)) {
                byte[] b = a.getAddress();
                boolean ula = b.length == 16 && (b[0] & 0xFE) == 0xFC;
                if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isSiteLocalAddress()
                        || a.isLinkLocalAddress() || a.isMulticastAddress() || ula)
                    throw new IllegalArgumentException("host resolves to a private address");
            }
        } catch (java.net.UnknownHostException e) {
            throw new IllegalArgumentException("host cannot be resolved");
        }
    }

    public Fetched fetch(String url) throws IOException {
        validate(url);
        Document doc = Jsoup.connect(url.trim())
                .timeout(15_000)
                .maxBodySize(maxBytes)
                .followRedirects(false)          // a redirect to another host would bypass the allowlist
                .userAgent("clinic-ai-ingest/0.1")
                .get();
        doc.select("script, style, nav, footer, header, aside, form, noscript").remove();
        Element root = doc.selectFirst("article, main");
        if (root == null) root = doc.body();
        String text = root.select("h1, h2, h3, h4, p, li, pre").stream()
                .map(Element::text)
                .filter(s -> !s.isBlank())
                .collect(Collectors.joining("\n"));
        if (text.length() < 200) throw new IOException("page has too little extractable text");
        return new Fetched(doc.title(), text);
    }
}
