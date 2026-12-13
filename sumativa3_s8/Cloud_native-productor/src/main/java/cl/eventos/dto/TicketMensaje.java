package cl.eventos.dto;

import java.math.BigDecimal;

public record TicketMensaje(
    String accion,
    String codigoTicket,
    String eventoId,
    String usuarioId,
    BigDecimal precio,
    String s3Key
) {}