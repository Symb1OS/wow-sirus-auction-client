package ru.namibios;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());

    public record UploadResult(Integer status, SyncResponse response) {
    }

    private HttpResult send(String url, byte[] bytes) {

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

            return new HttpResult(statusCode, response.body());

        } catch (Exception e) {
            log.error("", e);
        }

        return null;
    }

    public UploadResult uploadPrice(byte[] bytes) {
        HttpResult result = send(
                String.format(PRICE_IMPORT_URL,
                        Config.getInstance().getHost(),
                        Config.getInstance().getPort()),
                bytes);
        if (result == null) {
            return new UploadResult(null, null);
        }
        SyncResponse response = result.status() == 200 ? parsePriceResponse(result.body()) : null;
        return new UploadResult(result.status(), response);
    }

    static SyncResponse parsePriceResponse(String body) {
        if (body == null) {
            return null;
        }
        try {
            return MAPPER.readValue(body, SyncResponse.class);
        } catch (JsonProcessingException e) {
            log.warn("Cannot parse price response, falling back to status handling: {}", e.getMessage());
            return null;
        }
    }

    public Integer uploadHistory(byte[] bytes) {
        HttpResult result = send(String.format(HISTORY_IMPORT_URL,
                        Config.getInstance().getHost(),
                        Config.getInstance().getPort()),
                bytes);
        return result == null ? null : result.status();
    }

    private record HttpResult(Integer status, String body) {
    }
}