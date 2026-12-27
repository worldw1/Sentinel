package dev.sentinel;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.logging.Logger;

final class Discord {
    private final Logger logger;
    private volatile URI uri;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ThreadPoolExecutor queue = new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(100), r -> { Thread t = new Thread(r,"Sentinel-Discord"); t.setDaemon(true); return t; });
    Discord(Logger logger) { this.logger = logger; }
    void configure(Path folder, boolean enabled) throws IOException {
        uri = null;
        queue.getQueue().clear();
        if (!enabled) return;
        String value = System.getenv("SENTINEL_WEBHOOK");
        Path file = folder.resolve("webhook.txt");
        if ((value==null || value.isBlank()) && Files.exists(file)) value = Files.readString(file);
        if (value==null || value.isBlank()) return;
        if (!value.trim().matches("https://discord[.]com/api/webhooks/[0-9]+/[A-Za-z0-9_-]+")) {
            logger.warning("Invalid Discord webhook. Notifications disabled."); return;
        }
        uri = URI.create(value.trim());
    }
    boolean ready() { return uri!=null; }
    boolean send(String message) {
        URI target = uri;
        if (target==null) return false;
        String safe = message.replaceAll("[\\p{Cntrl}]", " ").replace("\\","\\\\").replace("\"","\\\"");
        String body = "{\"allowed_mentions\":{\"parse\":[]},\"content\":\"Sentinel | "+safe+"\"}";
        try {
            queue.execute(() -> {
                try {
                    var request = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(8))
                        .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
                    for (int i=0;i<3 && target==uri;i++) {
                        var response = http.send(request,HttpResponse.BodyHandlers.discarding());
                        int status = response.statusCode();
                        if (status==429 && i<2) {
                            double sec = Double.parseDouble(response.headers().firstValue("Retry-After").orElse("3"));
                            Thread.sleep(Math.max(1000, Math.min(60000, (long)Math.ceil(sec*1000))));
                            continue;
                        }
                        if (status/100!=2) logger.warning("Discord HTTP "+status);
                        return;
                    }
                } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                catch (Exception ex) { logger.warning("Discord delivery failed. Check network and webhook."); }
            });
            return true;
        } catch (RejectedExecutionException ex) { logger.warning("Discord queue full."); return false; }
    }
    void close() { uri=null; queue.shutdownNow(); http.shutdownNow(); }
}
