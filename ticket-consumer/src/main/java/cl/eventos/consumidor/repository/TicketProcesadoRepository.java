package cl.eventos.consumidor.repository;

import cl.eventos.consumidor.model.TicketProcesado;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketProcesadoRepository extends JpaRepository<TicketProcesado, Long> {
}
