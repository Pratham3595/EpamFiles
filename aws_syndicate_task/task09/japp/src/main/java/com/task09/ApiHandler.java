package com.task09;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.annotations.lambda.LambdaUrlConfig;
import com.syndicate.deployment.model.RetentionSetting;
import com.syndicate.deployment.model.lambda.url.AuthType;
import com.syndicate.deployment.model.lambda.url.InvokeMode;
import com.task09.sdk.OpenMeteoClient;

import java.util.HashMap;
import java.util.Map;

@LambdaHandler(
    lambdaName = "api_handler",
    roleName = "api_handler-role",
    isPublishVersion = true,
    aliasName = "${lambdas_alias_name}",
    logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED,
    layers = {"open_meteo_sdk"}
)
@LambdaUrlConfig(
    authType = AuthType.NONE,
    invokeMode = InvokeMode.BUFFERED
)
public class ApiHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    private final OpenMeteoClient openMeteoClient = new OpenMeteoClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public Map<String, Object> handleRequest(Map<String, Object> event, Context context) {
        String path = extractPath(event);
        String method = extractMethod(event);

        System.out.println("Request: " + method + " " + path);

        if ("/weather".equals(path) && "GET".equalsIgnoreCase(method)) {
            return handleWeather();
        }

        return badRequest(path, method);
    }

    private Map<String, Object> handleWeather() {
        try {
            String weatherJson = openMeteoClient.getWeatherForecast();
            Object weatherData = objectMapper.readValue(weatherJson, Object.class);

            Map<String, Object> response = new HashMap<>();
            response.put("statusCode", 200);
            response.put("headers", Map.of("Content-Type", "application/json"));
            response.put("body", objectMapper.writeValueAsString(weatherData));
            return response;
        } catch (Exception e) {
            System.err.println("Error fetching weather: " + e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("statusCode", 500);
            response.put("body", "{\"message\":\"Internal server error\"}");
            return response;
        }
    }

    private Map<String, Object> badRequest(String path, String method) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("statusCode", 400);
            body.put("message", "Bad request syntax or unsupported method. Request path: " + path + ". HTTP method: " + method);

            Map<String, Object> response = new HashMap<>();
            response.put("statusCode", 400);
            response.put("headers", Map.of("Content-Type", "application/json"));
            response.put("body", objectMapper.writeValueAsString(body));
            return response;
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("statusCode", 400);
            response.put("body", "{\"statusCode\":400,\"message\":\"Bad request\"}");
            return response;
        }
    }

    private String extractPath(Map<String, Object> event) {
        // Lambda Function URL format
        Object rawPath = event.get("rawPath");
        if (rawPath != null) return rawPath.toString();

        // API Gateway v2 format
        Object requestContext = event.get("requestContext");
        if (requestContext instanceof Map) {
            Object http = ((Map<?, ?>) requestContext).get("http");
            if (http instanceof Map) {
                Object p = ((Map<?, ?>) http).get("path");
                if (p != null) return p.toString();
            }
        }

        // API Gateway v1
        Object resource = event.get("resource");
        if (resource != null) return resource.toString();

        return "/";
    }

    private String extractMethod(Map<String, Object> event) {
        // Lambda Function URL / API Gateway v2
        Object requestContext = event.get("requestContext");
        if (requestContext instanceof Map) {
            Object http = ((Map<?, ?>) requestContext).get("http");
            if (http instanceof Map) {
                Object m = ((Map<?, ?>) http).get("method");
                if (m != null) return m.toString();
            }
        }

        // API Gateway v1
        Object httpMethod = event.get("httpMethod");
        if (httpMethod != null) return httpMethod.toString();

        return "GET";
    }
}
