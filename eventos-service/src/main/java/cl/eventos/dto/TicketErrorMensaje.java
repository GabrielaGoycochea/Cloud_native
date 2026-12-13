package cl.eventos.dto;

import java.time.LocalDateTime;

/**
 * Mensaje que viaja por la cola 2 (errores).
 * origen: GENERACION | PUBLICACION_COLA1 | CONSUMO_BD
 */
public record TicketErrorMensaje(String origen, String error, String payloadOriginal,
                                 LocalDateTime fecha) {
}
