package cl.eventos.repository;

import cl.eventos.model.ResumenCompra;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumenCompraRepository extends JpaRepository<ResumenCompra, Long> {
}