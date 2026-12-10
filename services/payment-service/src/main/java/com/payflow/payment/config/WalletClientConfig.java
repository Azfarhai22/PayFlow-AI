package com.payflow.payment.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class WalletClientConfig {

    @Bean
    public RestClient walletRestClient(
            RestClient.Builder builder,
            @Value("${services.wallet.base-url}")String walletBaseUrl){

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        return builder
                .baseUrl(walletBaseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
