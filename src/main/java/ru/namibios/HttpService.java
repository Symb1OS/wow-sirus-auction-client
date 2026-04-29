package ru.namibios;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
public class HttpService {

    private static final String PRICE_IMPORT_URL = "https://%s:%s/synchronization/price";
    private static final String HISTORY_IMPORT_URL = "https://%s:%s/synchronization/history";

    private static final String TOKEN_URL = "https://keycloak.namibios.ru/realms/auctionator/protocol/openid-connect/token";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private String bearer;

    private String getBearerToken() {
        try (HttpClient client = HttpClient.newHttpClient()) {

            Map<String, String> params = Map.of(
                    "client_id", "syncronization",
                    "client_secret", "OonUgvZd5LX4sSO05PCYeLHrVsjuxvUT",
                    "scope", "sync",
                    "grant_type", "client_credentials"
            );

            String form = params.entrySet().stream()
                    .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" +
                            URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));

            HttpRequest request = HttpRequest.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .timeout(Duration.ofSeconds(10))
                    .uri(URI.create(TOKEN_URL))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.error("Failed to get token, status: {}", response.statusCode());
                return null;
            }

            return extractAccessToken(response.body());

        } catch (Exception e) {
            log.error("Error getting token", e);
        }

        return null;
    }

    private String extractAccessToken(String body) {
        try {
            Map<String, Object> responseMap = objectMapper.readValue(body, new TypeReference<>() {});
            return (String) responseMap.get("access_token");
        } catch (Exception e) {
            log.error("Error parsing token response", e);
            return null;
        }
    }

    private Integer send(String url, byte[] bytes) {

        if (bearer == null) {
            bearer = getBearerToken();
        }

        String zone = ZoneId.systemDefault().toString();
        String offset = OffsetDateTime.now().getOffset().toString();

        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/octet-stream")
                    .header("Authorization", "Bearer " + bearer)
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