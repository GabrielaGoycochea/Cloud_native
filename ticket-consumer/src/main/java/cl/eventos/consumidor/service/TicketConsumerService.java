package cl.eventos.consumidor.service;

import cl.eventos.consumidor.config.RabbitConfig;
import cl.eventos.consumidor.dto.ConsumoResultado;
import cl.eventos.consumidor.dto.TicketMensaje;
import cl.eventos.consumidor.model.TicketProcesado;
import cl.eventos.consumidor.repository.TicketProcesadoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Consumidor: lee la cola 1 y guarda los tickets en PostgreSQL. */
@Service
public class TicketConsumerService {

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final ObjectMapper objectMapper;
    private final ErrorProducer errorProducer;
    private final TicketProcesadoRepository repository;

    public TicketConsumerService(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin, ObjectMapper objectMapper,
                                 ErrorProducer errorProducer, TicketProcesadoRepository repository) {
        this.rabbitTemplate = rabbitTemplate;
        this.amqpAdmin = amqpAdmin;
        this.objectMapper = objectMapper;
        this.errorProducer = errorProducer;
        this.repository = repository;
    }

    public ConsumoResultado consumir() {
        List<TicketProcesado> guardados = new ArrayList<>();
        int errores = 0;
        Object mensaje;
        while ((mensaje = rabbitTemplate.receiveAndConvert(RabbitConfig.QUEUE_TICKETS)) != null) {
            String json = mensaje.toString();
            try {
                TicketMensaje t = objectMapper.readValue(json, TicketMensaje.class);
                TicketProcesado p = new TicketProcesado();
                p.setCodigoTicket(t.codigoTicket());
                p.setEventoId(t.eventoId());
                p.setUsuarioId(t.usuarioId());
                p.setPrecio(t.precio());
                p.setEstado(t.estado());
                p.setS3Key(t.s3Key());
                p.setFechaCreacion(t.fechaCreacion());
                p.setFechaRecepcion(LocalDateTime.now());
                guardados.add(repository.save(p));
            } catch (Exception e) {
                errorProducer.enviarACola2("CONSUMO_BD", e.getMessage(), json);
                errores++;
            }
        }
        return new ConsumoResultado(guardados.size(), errores, guardados);
    }

    public List<TicketProcesado> listarProcesados() {
        return repository.findAll();
    }

    public Map<String, Integer> estadoColas() {
        Map<String, Integer> estado = new LinkedHashMap<>();
        estado.put(RabbitConfig.QUEUE_TICKETS, contar(RabbitConfig.QUEUE_TICKETS));
        estado.put(RabbitConfig.QUEUE_ERRORES, contar(RabbitConfig.QUEUE_ERRORES));
        return estado;
    }

    private int contar(String cola) {
        QueueInformation info = amqpAdmin.getQueueInfo(cola);
        return info == null ? 0 : info.getMessageCount();
    }
}
