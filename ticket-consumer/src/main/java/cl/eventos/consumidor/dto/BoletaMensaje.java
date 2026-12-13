package cl.eventos.consumidor.dto;

import java.math.BigDecimal;

public record BoletaMensaje(Long numeroResumen, String evento, Integer cantidad,
                            BigDecimal precioUnitario, BigDecimal precioTotal) {
}
