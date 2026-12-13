package cl.eventos.consumidor.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Tabla nueva en PostgreSQL (distinta a las usadas en las sumativas anteriores). */
@Entity
@Table(name = "TICKETS_PROCESADOS")
public class TicketProcesado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    @Column(name = "CODIGO_TICKET")
    private String codigoTicket;

    @Column(name = "EVENTO_ID")
    private String eventoId;

    @Column(name = "USUARIO_ID")
    private String usuarioId;

    @Column(name = "PRECIO")
    private BigDecimal precio;

    @Column(name = "ESTADO")
    private String estado;

    @Column(name = "S3_KEY")
    private String s3Key;

    @Column(name = "FECHA_CREACION")
    private LocalDateTime fechaCreacion;

    @Column(name = "FECHA_RECEPCION")
    private LocalDateTime fechaRecepcion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigoTicket() { return codigoTicket; }
    public void setCodigoTicket(String codigoTicket) { this.codigoTicket = codigoTicket; }
    public String getEventoId() { return eventoId; }
    public void setEventoId(String eventoId) { this.eventoId = eventoId; }
    public String getUsuarioId() { return usuarioId; }
    public void setUsuarioId(String usuarioId) { this.usuarioId = usuarioId; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getS3Key() { return s3Key; }
    public void setS3Key(String s3Key) { this.s3Key = s3Key; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
    public LocalDateTime getFechaRecepcion() { return fechaRecepcion; }
    public void setFechaRecepcion(LocalDateTime fechaRecepcion) { this.fechaRecepcion = fechaRecepcion; }
}
