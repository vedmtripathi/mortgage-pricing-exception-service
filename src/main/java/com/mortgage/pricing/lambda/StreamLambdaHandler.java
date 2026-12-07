package com.mortgage.pricing.lambda;

import com.amazonaws.serverless.exceptions.ContainerInitializationException;
import com.amazonaws.serverless.proxy.model.AwsProxyResponse;
import com.amazonaws.serverless.proxy.model.HttpApiV2ProxyRequest;
import com.amazonaws.serverless.proxy.spring.SpringBootLambdaContainerHandler;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import com.mortgage.pricing.PricingExceptionApplication;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * AWS Lambda entry point bridging API Gateway HTTP API (v2) proxy events into
 * {@link PricingExceptionApplication}. Synchronous static initialization ensures the Spring
 * Boot context is fully booted during Lambda INIT so SnapStart snapshots the warmed application.
 */
public class StreamLambdaHandler implements RequestStreamHandler {

    private static final SpringBootLambdaContainerHandler<HttpApiV2ProxyRequest, AwsProxyResponse> HANDLER;

    static {
        try {
            // Initialize Spring Boot synchronously during Lambda INIT for SnapStart snapshot readiness
            HANDLER = SpringBootLambdaContainerHandler.getHttpApiV2ProxyHandler(PricingExceptionApplication.class);
        } catch (ContainerInitializationException e) {
            throw new IllegalStateException("Could not initialize Spring Boot application", e);
        } // ends: try-catch
    } // ends: static

    /**
     * Proxies an incoming API Gateway HTTP API v2 event stream through the initialized Spring Boot container.
     *
     * @param inputStream Lambda input event stream
     * @param outputStream Lambda response output stream
     * @param context AWS Lambda execution context
     * @throws IOException if stream reading or writing fails
     */
    @Override
    public void handleRequest(InputStream inputStream, OutputStream outputStream, Context context)
            throws IOException {
        HANDLER.proxyStream(inputStream, outputStream, context);
    } // ends: handleRequest
} // ends: class
