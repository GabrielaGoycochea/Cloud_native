package cl.eventos.consumidor.repository;

import cl.eventos.consumidor.model.ResumenCompra;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumenCompraRepository extends JpaRepository<ResumenCompra, Long> {
}