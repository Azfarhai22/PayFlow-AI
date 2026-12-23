package com.payflow.payment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RazorpayClientConfig {

    @Bean
    public RestClient razorpayRestClient(
            RestClient.Builder builder,
            RazorpayProperties razorpayProperties
    ) {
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
