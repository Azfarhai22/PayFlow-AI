package com.payflow.payment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Configuration
public class RazorpayClientConfig {

    private static final Logger log = LoggerFactory.getLogger(RazorpayClientConfig.class);

    @Bean
    public RestClient razorpayRestClient(
            RestClient.Builder builder,
            RazorpayProperties razorpayProperties,
            ConfigurableEnvironment environment
    ) {
        String keyId = razorpayProperties.keyId();
        String keySecret = razorpayProperties.keySecret();

        log.info(
                "Razorpay credential configuration: keyIdPresent={}, keyIdPrefix={}, keySecretPresent={}",
                keyId != null && !keyId.isBlank(),
                keyId != null && keyId.startsWith("rzp_test_") ? "rzp_test_" :
                        keyId != null && keyId.startsWith("rzp_live_") ? "rzp_live_" : "unknown",
                keySecret != null && !keySecret.isBlank()
        );
        log.info("Razorpay credential fingerprints (SHA-256, first 12 hex): keyId={}, keySecret={}",
                fingerprint(keyId), fingerprint(keySecret));
        logCredentialPropertySources(environment);
        logRawEnvironmentVariableDiagnostic();

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(Duration.ofSeconds(15));

        return builder
                .baseUrl(razorpayProperties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }
    /**
     * Logs only non-reversible fingerprints of property-source candidates.
     * This helps identify which Spring property source supplies the Razorpay
     * secret without exposing the credential itself.
     */
    private void logCredentialPropertySources(ConfigurableEnvironment environment) {
        String propertyName = "razorpay.key-secret";
        for (PropertySource<?> propertySource : environment.getPropertySources()) {
            Object candidate = propertySource.getProperty(propertyName);
            if (candidate instanceof String value && !value.isBlank()) {
                log.info(
                        "Razorpay property source: property={}, source={}, fingerprint={}",
                        propertyName,
                        propertySource.getName(),
                        fingerprint(value)
                );
            }
        }
    }

    /**
     * Compares the raw process environment variable with Spring's resolved
     * property without exposing either credential value.
     */
    private void logRawEnvironmentVariableDiagnostic() {
        log.info(
                "Razorpay process environment presence: keyId={}, keySecret={}, webhookSecret={}",
                isPresentInProcessEnvironment("RAZORPAY_KEY_ID"),
                isPresentInProcessEnvironment("RAZORPAY_KEY_SECRET"),
                isPresentInProcessEnvironment("RAZORPAY_WEBHOOK_SECRET")
        );

        log.info(
                "Razorpay-related environment variable names visible to Java: {}",
                System.getenv().keySet().stream()
                        .filter(name -> name.toUpperCase(java.util.Locale.ROOT).contains("RAZORPAY"))
                        .sorted()
                        .toList()
        );

        String environmentSecret = System.getenv("RAZORPAY_KEY_SECRET");
        String systemPropertySecret = System.getProperty("RAZORPAY_KEY_SECRET");

        log.info(
                "Razorpay raw secret sources: environmentVariablePresent={}, environmentVariableFingerprint={}, systemPropertyPresent={}, systemPropertyFingerprint={}",
                environmentSecret != null && !environmentSecret.isBlank(),
                fingerprint(environmentSecret),
                systemPropertySecret != null && !systemPropertySecret.isBlank(),
                fingerprint(systemPropertySecret)
        );
    }

    private boolean isPresentInProcessEnvironment(String name) {
        String value = System.getenv(name);
        return value != null && !value.isBlank();
    }

    private String fingerprint(String value) {
        if (value == null) {
            return "missing";
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 12);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
