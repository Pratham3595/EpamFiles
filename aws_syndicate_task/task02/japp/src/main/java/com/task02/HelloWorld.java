package com.task02;

import java.util.HashMap;
import java.util.Map;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.annotations.lambda.LambdaUrlConfig;
import com.syndicate.deployment.model.RetentionSetting;
import com.syndicate.deployment.model.lambda.url.AuthType;
import com.syndicate.deployment.model.lambda.url.InvokeMode;

@LambdaHandler(
        lambdaName = "hello_world",
        roleName = "hello_world-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@LambdaUrlConfig(
        authType = AuthType.NONE,
        invokeMode = InvokeMode.BUFFERED
)
public class HelloWorld implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    @Override
    public Map<String, Object> handleRequest(Map<String, Object> inputEvent, Context lambdaContext) {

        Map<String, Object> finalResponse = new HashMap<>();
        int httpStatus;
        String responseMessage;

        try {
            Map<String, Object> ctx = extractContext(inputEvent);
            String httpMethod = extractMethod(ctx);
            String requestPath = extractPath(ctx);

            if (isValidRequest(httpMethod, requestPath)) {
                httpStatus = 200;
                responseMessage = "Hello from Lambda";
            } else {
                httpStatus = 400;
                responseMessage = buildErrorMessage(httpMethod, requestPath);
            }

        } catch (Exception ex) {
            httpStatus = 400;
            responseMessage = "Bad request syntax or unsupported method.";
        }

        finalResponse.put("statusCode", httpStatus);
        finalResponse.put("body", buildJsonBody(httpStatus, responseMessage));

        return finalResponse;
    }

    private Map<String, Object> extractContext(Map<String, Object> event) {
        return (Map<String, Object>) event.get("requestContext");
    }

    private String extractMethod(Map<String, Object> ctx) {
        Map<String, Object> httpData = (Map<String, Object>) ctx.get("http");
        return (String) httpData.get("method");
    }

    private String extractPath(Map<String, Object> ctx) {
        Map<String, Object> httpData = (Map<String, Object>) ctx.get("http");
        return (String) httpData.get("path");
    }

    private boolean isValidRequest(String method, String path) {
        return "GET".equalsIgnoreCase(method) && "/hello".equals(path);
    }

    private String buildErrorMessage(String method, String path) {
        return "Bad request syntax or unsupported method. Request path: "
                + path + ". HTTP method: " + method;
    }

    private String buildJsonBody(int code, String msg) {
        return "{"
                + "\"statusCode\":" + code + ","
                + "\"message\":\"" + msg + "\""
                + "}";
    }
}