package com.demo.booking.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class ClientConfig {

    @Bean
    public RestClient hotelClient(RestClient.Builder builder, @Value("${app.services.hotel.url}") String url,
                                  @Value("${app.client.connect-timeout-ms:500}") int connect,
                                  @Value("${app.client.hotel.read-timeout-ms:1200}") int read) {
        return build(builder, url, connect, read);
    }

    @Bean
    public RestClient flightClient(RestClient.Builder builder, @Value("${app.services.flight.url}") String url,
                                   @Value("${app.client.connect-timeout-ms:500}") int connect,
                                   @Value("${app.client.flight.read-timeout-ms:1200}") int read) {
        return build(builder, url, connect, read);
    }

    @Bean
    public RestClient paymentClient(RestClient.Builder builder, @Value("${app.services.payment.url}") String url,
                                    @Value("${app.client.connect-timeout-ms:500}") int connect,
                                    @Value("${app.client.payment.read-timeout-ms:1200}") int read) {
        return build(builder, url, connect, read);
    }

    @Bean
    public RestClient catalogClient(RestClient.Builder builder, @Value("${app.services.catalog.url}") String url,
                                    @Value("${app.client.connect-timeout-ms:500}") int connect,
                                    @Value("${app.client.catalog.read-timeout-ms:1200}") int read) {
        return build(builder, url, connect, read);
    }

    private RestClient build(RestClient.Builder builder, String url, int connect, int read) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connect);
        factory.setReadTimeout(read);
        return builder.baseUrl(url).requestFactory(factory).build();
    }
}
