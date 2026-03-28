package com.eurochem.testtask.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

@Component
public class CounterpartiesClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public CounterpartiesClient(
            ObjectMapper objectMapper,
            @Value("${app.counterparties.base-url}") String baseUrl
    ) {
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl;
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    /**
     * Calls counterparties stub and returns a list of items.
     * Supports multiple response shapes: array, {content:[]}, {data:[]}, {result:[]}.
     */
    public List<JsonNode> fetchCounterparties() {
        String body = restClient.get()
                .uri("/rest/counterparties/getList")
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);

        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode arr = root;
            if (root != null && root.isObject()) {
                if (root.has("content")) arr = root.get("content");
                else if (root.has("data")) arr = root.get("data");
                else if (root.has("result")) arr = root.get("result");
                else if (root.has("items")) arr = root.get("items");
            }

            List<JsonNode> result = new ArrayList<>();
            if (arr != null && arr.isArray()) {
                arr.forEach(result::add);
            }
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse response from counterparties stub at " + baseUrl, e);
        }
    }
}

