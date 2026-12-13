package cl.eventos.consumidor.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Mensaje de la cola 1 (mismo contrato JSON que publica el productor). */
public record TicketMensaje(String codigoTicket, String eventoId, String usuarioId,
                            BigDecimal precio, String estado, String s3Key,
                            LocalDateTime fechaCreacion) {
}
