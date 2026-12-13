package cl.eventos.consumidor.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String QUEUE = "boletas.queue";          // boletas de compras
    public static final String QUEUE_TICKETS = "tickets.cola1";  // tickets correctos
    public static final String QUEUE_ERRORES = "tickets.cola2";  // mensajes con errores

    // Declaracion idempotente: mismos argumentos que en el productor
    @Bean
    public Queue boletasQueue() { return new Queue(QUEUE, true); }

    @Bean
    public Queue ticketsQueue() { return new Queue(QUEUE_TICKETS, true); }

    @Bean
    public Queue erroresQueue() { return new Queue(QUEUE_ERRORES, true); }
}
