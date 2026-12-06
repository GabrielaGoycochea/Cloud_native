package cl.eventos.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    public static final String QUEUE = "boletas.queue";

    @Bean
    public Queue boletasQueue() {
        return new Queue(QUEUE, true);
    }
}
