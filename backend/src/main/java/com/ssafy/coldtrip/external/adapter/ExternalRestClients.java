package com.ssafy.coldtrip.external.adapter;

import java.time.Duration;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 외부 API용 {@link RestClient}에 공통 Base URL과 연결/읽기 타임아웃을 적용합니다.
 */
final class ExternalRestClients {

    private ExternalRestClients() {
    }

    static RestClient build(RestClient.Builder builder, String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return builder.baseUrl(baseUrl).requestFactory(factory).build();
    }
}
