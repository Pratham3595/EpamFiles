package com.task09.sdk;


import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Lightweight SDK for fetching weather forecasts from the Open-Meteo API.
 */
public class OpenMeteoClient {

    private static final String OPEN_METEO_URL =
            "https://api.open-meteo.com/v1/forecast" +
            "?latitude=50.4375" +
            "&longitude=30.5" +
            "&hourly=temperature_2m,relative_humidity_2m,wind_speed_10m" +
            "&current=temperature_2m,wind_speed_10m";

    private final HttpClient httpClient;

    public OpenMeteoClient() {
        this.httpClient = HttpClient.newHttpClient();
    }

    /**
     * Fetches the latest weather forecast from Open-Meteo API.
     *
     * @return raw JSON string from the API
     * @throws Exception on HTTP or connection failure
     */
    public String getWeatherForecast() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OPEN_METEO_URL))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Open-Meteo API returned status: " + response.statusCode());
        }

        return response.body();
    }
}
