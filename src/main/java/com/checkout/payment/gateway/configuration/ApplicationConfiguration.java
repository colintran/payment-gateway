package com.checkout.payment.gateway.configuration;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class ApplicationConfiguration {

  @Value("${bank.base-url}")
  private String bankBaseUrl;

  @Value("${bank.connect-timeout-ms}")
  private int connectTimeoutMs;

  @Value("${bank.read-timeout-ms}")
  private int readTimeoutMs;

  @Bean
  public RestClient restClient() {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
    factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

    return RestClient.builder()
        .baseUrl(bankBaseUrl)
        .requestFactory(factory)
        .build();
  }
}
