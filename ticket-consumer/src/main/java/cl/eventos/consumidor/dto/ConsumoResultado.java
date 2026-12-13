package cl.eventos.consumidor.dto;

import cl.eventos.consumidor.model.TicketProcesado;
import java.util.List;

public record ConsumoResultado(int procesados, int enviadosACola2, List<TicketProcesado> tickets) {
}
