package com.iset.offer;

import java.net.http.HttpClient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate(
            @Value("${resqlink.internal.service-key:resqlink-internal-dev-key}")
            String internalServiceKey) {
        HttpClient httpClient = HttpClient.newHttpClient();
        RestTemplate restTemplate = new RestTemplate(
                new JdkClientHttpRequestFactory(httpClient));
        restTemplate.getInterceptors().add((request, body, execution) -> {
            request.getHeaders().set("X-Internal-Service-Key", internalServiceKey);
            return execution.execute(request, body);
        });
        return restTemplate;
    }
}
