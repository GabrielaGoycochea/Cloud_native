package cl.eventos.consumidor.controller;

import cl.eventos.consumidor.config.RabbitConfig;
import cl.eventos.consumidor.dto.BoletaMensaje;
import cl.eventos.consumidor.model.ResumenCompra;
import cl.eventos.consumidor.repository.ResumenCompraRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/boletas")
public class BoletaController {

    private final RabbitTemplate rabbitTemplate;
    private final ResumenCompraRepository repository;
    private final ObjectMapper objectMapper;

    public BoletaController(RabbitTemplate rabbitTemplate, ResumenCompraRepository repository,
                            ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    // Consume los mensajes de la cola y los guarda en la tabla nueva
    @PostMapping("/consumir")
    public List<ResumenCompra> consumir() throws JsonProcessingException {
        List<ResumenCompra> guardados = new ArrayList<>();
        Object mensaje;
        while ((mensaje = rabbitTemplate.receiveAndConvert(RabbitConfig.QUEUE)) != null) {
            String json = (mensaje instanceof byte[] bytes)
                    ? new String(bytes, StandardCharsets.UTF_8)
                    : mensaje.toString();
            BoletaMensaje b = objectMapper.readValue(json, BoletaMensaje.class);
            ResumenCompra r = new ResumenCompra();
            r.setNumeroResumen(b.numeroResumen());
            r.setEvento(b.evento());
            r.setCantidad(b.cantidad());
            r.setPrecioUnitario(b.precioUnitario());
            r.setPrecioTotal(b.precioTotal());
            r.setFechaRecepcion(LocalDateTime.now());
            guardados.add(repository.save(r));
        }
        return guardados;
    }

    // Lista lo que ya se guardó
    @GetMapping
    public List<ResumenCompra> listar() {
        return repository.findAll();
    }
}