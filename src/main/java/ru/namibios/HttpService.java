package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Slf4j
public class HttpService {

    private static final String PRICE_IMPORT_URL = "http://%s:%s/synchronization/price";
    private static final String HISTORY_IMPORT_URL = "http://%s:%s/synchronization/history";

    private Integer send(String url, byte[] bytes) {
        try (HttpClient client = HttpClient.newHttpClient()) {

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("user", "symbios")
                    .header("Content-Type", "application/octet-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            int statusCode = response.statusCode();
            log.debug("{} response status: {}", url, statusCode);

            return statusCode;

        } catch (Exception e) {
            log.error("", e);
        }

        return null;
    }

    public Integer uploadPrice(byte[] bytes) {
        return send(
                String.format(PRICE_IMPORT_URL,
                        System.getProperty("ip"),
                        System.getProperty("port")),
                bytes);
    }

    public Integer uploadHistory(byte[] bytes) {
        return send(String.format(HISTORY_IMPORT_URL,
                System.getProperty("ip"),
                System.getProperty("port")),
                bytes);
    }
}