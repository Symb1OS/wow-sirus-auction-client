package ru.namibios;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SyncResponse(
        boolean success,
        @JsonProperty("updatedCount") Integer updatedCount,
        @JsonProperty("scanTimestamp") Instant scanTimestamp,
        String message) {
}
