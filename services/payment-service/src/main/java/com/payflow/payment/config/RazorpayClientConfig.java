package com.payflow.payment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RazorpayClientConfig {

    private static final Logger log = LoggerFactory.getLogger(RazorpayClientConfig.class);

    @Bean
    public RestClient razorpayRestClient(
            RestClient.Builder builder,
            RazorpayProperties razorpayProperties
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
}
