package cl.eventos.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * BFF (Backend for Frontend): unico punto de entrada del frontend.
 * Orquesta las llamadas a los endpoints que producen mensajes (eventos-service)
 * y a los que consumen mensajes de las colas (ticket-consumer), reenviando el token JWT.
 */
@RestController
@RequestMapping("/api/bff")
public class BffController {

    private final RestClient productor;
    private final RestClient consumidor;

    public BffController(@Qualifier("productorClient") RestClient productor,
                         @Qualifier("consumidorClient") RestClient consumidor) {
        this.productor = productor;
        this.consumidor = consumidor;
    }

    // ---------- Eventos ----------
    @GetMapping("/eventos")
    public JsonNode eventos(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return get(productor, "/api/eventos", auth);
    }

    // ---------- Boletas (boletas.queue) ----------
    // PRODUCE: la compra publica la boleta en la cola
    @PostMapping("/compras")
    public JsonNode comprar(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                            @RequestBody Map<String, Object> body) {
        return post(productor, "/api/compras", auth, body);
    }

    // CONSUME: saca las boletas de la cola y las guarda en la base de datos
    @PostMapping("/boletas/procesar")
    public JsonNode procesarBoletas(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return post(consumidor, "/api/boletas/consumir", auth, null);
    }

    @GetMapping("/boletas")
    public JsonNode boletas(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return get(consumidor, "/api/boletas", auth);
    }

    // ---------- Tickets (tickets.cola1 / tickets.cola2) ----------
    // PRODUCE: genera el ticket y lo publica en la cola 1 (si falla, va a la cola 2)
    @PostMapping("/tickets")
    public ResponseEntity<JsonNode> generarTicket(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                                                  @RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(post(productor, "/api/tickets/generar", auth, body));
    }

    // CONSUME: lee la cola 1 y guarda los tickets en la tabla TICKETS_PROCESADOS
    @PostMapping("/tickets/procesar")
    public JsonNode procesarTickets(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return post(consumidor, "/api/cola-tickets/consumir", auth, null);
    }

    @GetMapping("/tickets/procesados")
    public JsonNode ticketsProcesados(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return get(consumidor, "/api/cola-tickets/procesados", auth);
    }

    @GetMapping("/colas/estado")
    public JsonNode estadoColas(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return get(consumidor, "/api/cola-tickets/estado", auth);
    }

    // ---------- Orquestacion completa ----------
    // 1) produce el mensaje (cola 1)  2) lo consume y lo guarda en la BD  3) devuelve el estado de las colas
    @PostMapping("/tickets/flujo-completo")
    public ResponseEntity<Map<String, Object>> flujoCompleto(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                                                             @RequestBody Map<String, Object> body) {
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("ticket", post(productor, "/api/tickets/generar", auth, body));
        resultado.put("consumo", post(consumidor, "/api/cola-tickets/consumir", auth, null));
        resultado.put("colas", get(consumidor, "/api/cola-tickets/estado", auth));
        return ResponseEntity.status(HttpStatus.CREATED).body(resultado);
    }

    // ---------- Descargas (rol DESCARGA) ----------
    @GetMapping("/tickets/{id}/descargar")
    public ResponseEntity<byte[]> descargarPorId(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                                                 @PathVariable String id) {
        return descargar("/api/tickets/{id}/descargar", auth, id);
    }

    @GetMapping("/tickets/evento/{eventoId}/descargar")
    public ResponseEntity<byte[]> descargarPorEvento(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                                                     @PathVariable String eventoId) {
        return descargar("/api/tickets/evento/{eventoId}/descargar", auth, eventoId);
    }

    @GetMapping("/tickets/usuario/{usuarioId}/descargar")
    public ResponseEntity<byte[]> descargarPorUsuario(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                                                      @PathVariable String usuarioId) {
        return descargar("/api/tickets/usuario/{usuarioId}/descargar", auth, usuarioId);
    }

    // ---------- Utilidades ----------
    private JsonNode get(RestClient client, String uri, String auth) {
        return client.get().uri(uri).header(HttpHeaders.AUTHORIZATION, auth)
                .retrieve().body(JsonNode.class);
    }

    private JsonNode post(RestClient client, String uri, String auth, Object body) {
        RestClient.RequestBodySpec spec = client.post().uri(uri).header(HttpHeaders.AUTHORIZATION, auth);
        if (body != null) {
            spec = spec.contentType(MediaType.APPLICATION_JSON);
            spec.body(body);
        }
        return spec.retrieve().body(JsonNode.class);
    }

    private ResponseEntity<byte[]> descargar(String uri, String auth, String variable) {
        ResponseEntity<byte[]> origen = productor.get().uri(uri, variable)
                .header(HttpHeaders.AUTHORIZATION, auth).retrieve().toEntity(byte[].class);
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.status(origen.getStatusCode());
        if (origen.getHeaders().getContentType() != null) {
            respuesta.contentType(origen.getHeaders().getContentType());
        }
        String disposicion = origen.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        if (disposicion != null) {
            respuesta.header(HttpHeaders.CONTENT_DISPOSITION, disposicion);
        }
        return respuesta.body(origen.getBody());
    }
}
