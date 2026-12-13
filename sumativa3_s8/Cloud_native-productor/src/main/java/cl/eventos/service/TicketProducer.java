package cl.eventos.service;

import cl.eventos.config.RabbitConfig;
import cl.eventos.dto.TicketMensaje;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class TicketProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public TicketProducer(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void enviarAColaPrincipal(TicketMensaje mensaje) {
        try {
            String json = objectMapper.writeValueAsString(mensaje);
            rabbitTemplate.convertAndSend(
                    RabbitConfig.EXCHANGE_NAME,
                    RabbitConfig.ROUTING_KEY_TICKETS,
                    json
            );
        } catch (Exception e) {
            throw new RuntimeException("Error al serializar o enviar mensaje a RabbitMQ", e);
        }
    }
}