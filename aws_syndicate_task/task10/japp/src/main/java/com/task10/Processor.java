package com.task10;

import com.amazonaws.services.dynamodbv2.AmazonDynamoDB;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDBClientBuilder;
import com.amazonaws.services.dynamodbv2.document.DynamoDB;
import com.amazonaws.services.dynamodbv2.document.Item;
import com.amazonaws.services.dynamodbv2.document.Table;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.annotations.lambda.LambdaUrlConfig;
import com.syndicate.deployment.model.RetentionSetting;
import com.syndicate.deployment.model.TracingMode;
import com.syndicate.deployment.model.lambda.url.AuthType;
import com.syndicate.deployment.model.lambda.url.InvokeMode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@LambdaHandler(
    lambdaName = "processor",
    roleName = "processor-role",
    isPublishVersion = true,
    aliasName = "${lambdas_alias_name}",
    logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED,
    tracingMode = TracingMode.Active
)
@LambdaUrlConfig(
    authType = AuthType.NONE,
    invokeMode = InvokeMode.BUFFERED
)
@EnvironmentVariables(value = {
    @EnvironmentVariable(key = "target_table", value = "${target_table}")
})
public class Processor implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    private static final String OPEN_METEO_URL =
        "https://api.open-meteo.com/v1/forecast?latitude=52.52&longitude=13.41" +
        "&current=temperature_2m,wind_speed_10m" +
        "&hourly=temperature_2m,relative_humidity_2m,wind_speed_10m";

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AmazonDynamoDB dynamoClient = AmazonDynamoDBClientBuilder.defaultClient();
    private final DynamoDB dynamoDB = new DynamoDB(dynamoClient);

    @Override
    public Map<String, Object> handleRequest(Map<String, Object> request, Context context) {
        try {
            // 1. Fetch weather from Open-Meteo API
            String weatherJson = fetchWeather();
            context.getLogger().log("Fetched weather data from Open-Meteo");

            // 2. Parse full response
            Map<String, Object> rawForecast = objectMapper.readValue(weatherJson, Map.class);

            // 3. Build forecast with required fields only
            Map<String, Object> forecast = buildForecast(rawForecast);

            // 4. Generate UUID and store in DynamoDB
            String id = UUID.randomUUID().toString();
            String tableName = System.getenv("target_table");

            Table table = dynamoDB.getTable(tableName);
            Item item = new Item()
                .withPrimaryKey("id", id)
                .withMap("forecast", forecast);
            table.putItem(item);

            context.getLogger().log("Stored forecast with id: " + id + " in table: " + tableName);

            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("id", id);
            responseBody.put("forecast", forecast);

            Map<String, Object> response = new HashMap<>();
            response.put("statusCode", 200);
            response.put("body", objectMapper.writeValueAsString(responseBody));
            return response;

        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("statusCode", 500);
            errorResponse.put("body", "{\"message\":\"Internal server error: " + e.getMessage() + "\"}");
            return errorResponse;
        }
    }

    private String fetchWeather() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(OPEN_METEO_URL))
            .GET()
            .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> buildForecast(Map<String, Object> raw) {
        Map<String, Object> forecast = new LinkedHashMap<>();
        forecast.put("elevation", raw.get("elevation"));
        forecast.put("generationtime_ms", raw.get("generationtime_ms"));
        forecast.put("latitude", raw.get("latitude"));
        forecast.put("longitude", raw.get("longitude"));
        forecast.put("timezone", raw.get("timezone"));
        forecast.put("timezone_abbreviation", raw.get("timezone_abbreviation"));
        forecast.put("utc_offset_seconds", raw.get("utc_offset_seconds"));

        // hourly: only temperature_2m and time
        Map<String, Object> rawHourly = (Map<String, Object>) raw.get("hourly");
        if (rawHourly != null) {
            Map<String, Object> hourly = new LinkedHashMap<>();
            hourly.put("temperature_2m", rawHourly.get("temperature_2m"));
            hourly.put("time", rawHourly.get("time"));
            forecast.put("hourly", hourly);
        }

        // hourly_units: only temperature_2m and time
        Map<String, Object> rawHourlyUnits = (Map<String, Object>) raw.get("hourly_units");
        if (rawHourlyUnits != null) {
            Map<String, Object> hourlyUnits = new LinkedHashMap<>();
            hourlyUnits.put("temperature_2m", rawHourlyUnits.get("temperature_2m"));
            hourlyUnits.put("time", rawHourlyUnits.get("time"));
            forecast.put("hourly_units", hourlyUnits);
        }

        return forecast;
    }
}
