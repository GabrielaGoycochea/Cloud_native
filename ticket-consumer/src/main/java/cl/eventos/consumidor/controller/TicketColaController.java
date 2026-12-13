package cl.eventos.consumidor.controller;

import cl.eventos.consumidor.dto.ConsumoResultado;
import cl.eventos.consumidor.model.TicketProcesado;
import cl.eventos.consumidor.service.TicketConsumerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cola-tickets")
public class TicketColaController {

    private final TicketConsumerService service;

    public TicketColaController(TicketConsumerService service) {
        this.service = service;
    }

    // Consume los mensajes de la cola 1 y los guarda en PostgreSQL
    @PostMapping("/consumir")
    public ConsumoResultado consumir() {
        return service.consumir();
    }

    // Lista lo guardado en PostgreSQL
    @GetMapping("/procesados")
    public List<TicketProcesado> procesados() {
        return service.listarProcesados();
    }

    // Cantidad de mensajes pendientes en cola 1 y cola 2
    @GetMapping("/estado")
    public Map<String, Integer> estado() {
        return service.estadoColas();
    }
}
