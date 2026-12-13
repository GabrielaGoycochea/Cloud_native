package cl.eventos.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // Cola de la experiencia anterior (boletas de compras)
    public static final String QUEUE = "boletas.queue";

    // Cola 1: tickets generados correctamente
    public static final String QUEUE_TICKETS = "tickets.cola1";

    // Cola 2: tickets/mensajes con errores
    public static final String QUEUE_ERRORES = "tickets.cola2";

    @Bean
    public Queue boletasQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Queue ticketsQueue() {
        return new Queue(QUEUE_TICKETS, true);
    }

    @Bean
    public Queue erroresQueue() {
        return new Queue(QUEUE_ERRORES, true);
    }
}
