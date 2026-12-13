package cl.eventos.dto;

import cl.eventos.model.Ticket;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Mensaje que viaja por la cola 1 (tickets). */
public record TicketMensaje(String codigoTicket, String eventoId, String usuarioId,
                            BigDecimal precio, String estado, String s3Key,
                            LocalDateTime fechaCreacion) {

    public static TicketMensaje desde(Ticket t) {
        return new TicketMensaje(t.getCodigoTicket(), t.getEventoId(), t.getUsuarioId(),
                t.getPrecio(), t.getEstado(), t.getS3Key(), t.getFechaCreacion());
    }
}
