package cl.eventos.service;

import cl.eventos.config.RabbitConfig;
import cl.eventos.dto.TicketErrorMensaje;
import cl.eventos.dto.TicketMensaje;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** Productor: publica en la cola 1 (tickets) y en la cola 2 (errores). */
@Service
public class TicketProducer {

    private static final Logger log = LoggerFactory.getLogger(TicketProducer.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public TicketProducer(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    /** Envia el ticket a la cola 1. Lanza excepcion si no se pudo publicar. */
    public void enviarACola1(TicketMensaje ticket) {
        rabbitTemplate.convertAndSend(RabbitConfig.QUEUE_TICKETS, toJson(ticket));
    }

    /** Envia un mensaje fallido a la cola 2. Nunca lanza excepcion (ultimo recurso). */
    public void enviarACola2(String origen, String error, String payloadOriginal) {
        try {
            TicketErrorMensaje msg = new TicketErrorMensaje(origen, error, payloadOriginal, LocalDateTime.now());
            rabbitTemplate.convertAndSend(RabbitConfig.QUEUE_ERRORES, toJson(msg));
        } catch (Exception e) {
            log.error("No se pudo enviar a la cola 2 (origen={}, error={}): {}", origen, error, e.getMessage());
        }
    }

    public String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo serializar el mensaje", e);
        }
    }
}
