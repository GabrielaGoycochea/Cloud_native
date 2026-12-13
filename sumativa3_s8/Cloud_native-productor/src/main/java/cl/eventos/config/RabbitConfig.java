package cl.eventos.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE_NAME = "tickets.exchange";
    public static final String QUEUE_TICKETS = "tickets.queue";
    public static final String QUEUE_TICKETS_ERROR = "tickets.error.queue";
    public static final String ROUTING_KEY_TICKETS = "tickets.routing.key";
    public static final String ROUTING_KEY_ERROR = "tickets.error.routing.key";

    @Bean
    public DirectExchange ticketsExchange() {
        return new DirectExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public Queue ticketsQueue() {
        return new Queue(QUEUE_TICKETS, true);
    }

    @Bean
    public Queue ticketsErrorQueue() {
        return new Queue(QUEUE_TICKETS_ERROR, true);
    }

    @Bean
    public Binding bindingTickets() {
        return BindingBuilder.bind(ticketsQueue())
                .to(ticketsExchange())
                .with(ROUTING_KEY_TICKETS);
    }

    @Bean
    public Binding bindingTicketsError() {
        return BindingBuilder.bind(ticketsErrorQueue())
                .to(ticketsExchange())
                .with(ROUTING_KEY_ERROR);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}