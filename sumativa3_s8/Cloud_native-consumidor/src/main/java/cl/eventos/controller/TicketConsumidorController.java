package cl.eventos.controller;

import cl.eventos.config.RabbitConfig;
import cl.eventos.dto.TicketMensaje;
import cl.eventos.model.TicketProcesado;
import cl.eventos.repository.TicketProcesadoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/tickets-consumidor", "/api/boletas"})
public class TicketConsumidorController {

    private final RabbitTemplate rabbitTemplate;
    private final TicketProcesadoRepository repository;
    private final ObjectMapper objectMapper;

    public TicketConsumidorController(RabbitTemplate rabbitTemplate,
                                      TicketProcesadoRepository repository,
                                      ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/consumir")
    public ResponseEntity<List<TicketProcesado>> consumirTickets() {
        List<TicketProcesado> guardados = new ArrayList<>();
        List<String> fallidos = new ArrayList<>();
        Object mensajeCrudo;

        while ((mensajeCrudo = rabbitTemplate.receiveAndConvert(RabbitConfig.QUEUE_TICKETS)) != null) {
            String json;
            try {
                json = (mensajeCrudo instanceof String)
                        ? (String) mensajeCrudo
                        : objectMapper.writeValueAsString(mensajeCrudo);
            } catch (Exception ex) {
                json = mensajeCrudo.toString();
            }

            try {
                JsonNode root = objectMapper.readTree(json);
                TicketProcesado entidad = new TicketProcesado();

                // Caso 1: Mensaje de compra/boleta ({"numeroResumen":5,"evento":"...","cantidad":1,"precioUnitario":...,"precioTotal":...})
                if (root.has("numeroResumen") && !root.has("codigoTicket")) {
                    int numResumen = root.path("numeroResumen").asInt(0);
                    String evento = root.path("evento").asText("EVENTO");
                    BigDecimal precioTotal = root.has("precioTotal")
                            ? root.get("precioTotal").decimalValue()
                            : BigDecimal.ZERO;

                    if (precioTotal.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalArgumentException("El precio total de la boleta debe ser mayor a 0");
                    }

                    entidad.setAccion("COMPRA_BOLETA");
                    entidad.setCodigoTicket("BOL-" + numResumen);
                    entidad.setEventoId(evento);
                    entidad.setUsuarioId("comprador-web");
                    entidad.setPrecio(precioTotal);
                    entidad.setS3Key("boletas/resumen-" + numResumen + ".pdf");
                    entidad.setFechaProcesamiento(LocalDateTime.now());
                } else {
                    // Caso 2: Mensaje estándar de TicketMensaje
                    TicketMensaje dto = objectMapper.readValue(json, TicketMensaje.class);

                    if (dto.codigoTicket() == null || dto.codigoTicket().isBlank()) {
                        throw new IllegalArgumentException("El código del ticket es obligatorio");
                    }
                    if (dto.precio() == null || dto.precio().compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalArgumentException("El precio del ticket debe ser mayor a 0");
                    }

                    entidad.setAccion(dto.accion());
                    entidad.setCodigoTicket(dto.codigoTicket());
                    entidad.setEventoId(dto.eventoId());
                    entidad.setUsuarioId(dto.usuarioId());
                    entidad.setPrecio(dto.precio());
                    entidad.setS3Key(dto.s3Key());
                    entidad.setFechaProcesamiento(LocalDateTime.now());
                }

                guardados.add(repository.save(entidad));

            } catch (Exception e) {
                rabbitTemplate.convertAndSend(
                        RabbitConfig.EXCHANGE_NAME,
                        RabbitConfig.ROUTING_KEY_ERROR,
                        json
                );
                fallidos.add("Mensaje enviado a Cola 2 (" + e.getMessage() + "): " + json);
            }
        }

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("cantidadProcesados", guardados.size());
        respuesta.put("procesadosExitosos", guardados.size());
        respuesta.put("ticketsGuardados", guardados);
        respuesta.put("enviadosAColaErrores", fallidos.size());
        respuesta.put("detalleErrores", fallidos);

        return ResponseEntity.ok(respuesta);
    }

    @GetMapping
    public List<TicketProcesado> listarProcesados() {
        return repository.findAll();
    }
}