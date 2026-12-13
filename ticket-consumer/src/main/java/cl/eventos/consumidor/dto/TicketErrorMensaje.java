package cl.eventos.consumidor.dto;

import java.time.LocalDateTime;

/** Mensaje de la cola 2. origen: CONSUMO_BD cuando lo genera este servicio. */
public record TicketErrorMensaje(String origen, String error, String payloadOriginal,
                                 LocalDateTime fecha) {
}
