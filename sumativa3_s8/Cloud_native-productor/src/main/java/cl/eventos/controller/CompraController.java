package cl.eventos.controller;

import cl.eventos.dto.CompraRequest;
import cl.eventos.dto.CompraResponse;
import cl.eventos.dto.BoletaMensaje;
import cl.eventos.model.Compra;
import cl.eventos.model.Evento;
import cl.eventos.repository.CompraRepository;
import cl.eventos.repository.EventoRepository;
import cl.eventos.service.BoletaProducer;

import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/compras")
public class CompraController {

    private final CompraRepository compraRepository;
    private final EventoRepository eventoRepository;
    private final BoletaProducer boletaProducer;

   public CompraController(CompraRepository compraRepository, EventoRepository eventoRepository,
                        BoletaProducer boletaProducer) {
    this.compraRepository = compraRepository;
    this.eventoRepository = eventoRepository;
    this.boletaProducer = boletaProducer;
}

    @GetMapping
public List<Compra> listarCompras() {
    return compraRepository.findAll();
}


    @PostMapping
    public CompraResponse comprar(@RequestBody CompraRequest request) {
        Evento evento = eventoRepository.findById(request.eventoId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado"));

        BigDecimal total = evento.getPrecio().multiply(BigDecimal.valueOf(request.cantidad()));

        Compra compra = new Compra();
        compra.setEvento(evento);
        compra.setCantidad(request.cantidad());
        compra.setPrecioUnitario(evento.getPrecio());
        compra.setPrecioTotal(total);
        Compra guardada = compraRepository.save(compra);

        boletaProducer.enviar(new BoletaMensaje(guardada.getId(), evento.getNombre(),
        request.cantidad(), evento.getPrecio(), total));

        return new CompraResponse(guardada.getId(), evento.getNombre(), request.cantidad(), evento.getPrecio(), total);
    }
}
