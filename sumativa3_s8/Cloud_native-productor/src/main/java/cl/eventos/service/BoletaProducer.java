package cl.eventos.service;

import cl.eventos.config.RabbitConfig;
import cl.eventos.dto.BoletaMensaje;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class BoletaProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public BoletaProducer(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void enviar(BoletaMensaje boleta) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.QUEUE_TICKETS, objectMapper.writeValueAsString(boleta));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo serializar la boleta", e);
        }
    }
}