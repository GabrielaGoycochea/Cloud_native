package cl.eventos.repository;

import cl.eventos.model.TicketProcesado;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketProcesadoRepository extends JpaRepository<TicketProcesado, Long> {
}