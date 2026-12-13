package cl.eventos.consumidor.service;

import cl.eventos.consumidor.config.RabbitConfig;
import cl.eventos.consumidor.dto.TicketErrorMensaje;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** Publica en la cola 2 los mensajes que este consumidor no pudo procesar. */
@Service
public class ErrorProducer {

    private static final Logger log = LoggerFactory.getLogger(ErrorProducer.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public ErrorProducer(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void enviarACola2(String origen, String error, String payloadOriginal) {
        try {
            TicketErrorMensaje msg = new TicketErrorMensaje(origen, error, payloadOriginal, LocalDateTime.now());
            rabbitTemplate.convertAndSend(RabbitConfig.QUEUE_ERRORES, objectMapper.writeValueAsString(msg));
        } catch (Exception e) {
            log.error("No se pudo enviar a la cola 2 (origen={}, error={}): {}", origen, error, e.getMessage());
        }
    }
}
