package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Slf4j
public class HttpService {

    private static final String PRICE_IMPORT_URL = "https://%s:%s/synchronization/price";
    private static final String HISTORY_IMPORT_URL = "https://%s:%s/synchronization/history";

    private Integer send(String url, byte[] bytes) {

        String zone = ZoneId.systemDefault().toString();
        String offset = OffsetDateTime.now().getOffset().toString();

        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(60))
                .build()) {

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/octet-stream")
                    .header("Key", Config.getInstance().getKey())
                    .header("Zone-Id", zone)
                    .header("Zone-Offset", offset)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            int statusCode = response.statusCode();
            log.debug("{} response status: {}, message: {}", url, statusCode, response.body());

            return statusCode;

        } catch (Exception e) {
            log.error("", e);
        }

        return null;
    }

    public Integer uploadPrice(byte[] bytes) {
        return send(
                String.format(PRICE_IMPORT_URL,
                        Config.getInstance().getHost(),
                        Config.getInstance().getPort()),
                bytes);
    }

    public Integer uploadHistory(byte[] bytes) {
        return send(String.format(HISTORY_IMPORT_URL,
                        Config.getInstance().getHost(),
                        Config.getInstance().getPort()),
                bytes);
    }
}