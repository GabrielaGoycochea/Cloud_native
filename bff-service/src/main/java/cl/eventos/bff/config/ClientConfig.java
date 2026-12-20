package cl.eventos.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Clientes HTTP hacia los dos microservicios que orquesta el BFF. */
@Configuration
public class ClientConfig {

    @Bean
    public RestClient productorClient(@Value("${servicios.productor.url}") String url) {
        return RestClient.builder().baseUrl(url).build();
    }

    @Bean
    public RestClient consumidorClient(@Value("${servicios.consumidor.url}") String url) {
        return RestClient.builder().baseUrl(url).build();
    }
}
