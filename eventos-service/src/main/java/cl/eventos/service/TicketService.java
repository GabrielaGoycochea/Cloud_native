package cl.eventos.service;

import cl.eventos.dto.EstadisticasEventoDTO;
import cl.eventos.dto.TicketMensaje;
import cl.eventos.dto.TicketRequest;
import cl.eventos.model.Ticket;
import cl.eventos.repository.TicketRepository;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final S3Client s3Client;
    private final TicketProducer ticketProducer;

    @Value("${efs.path:/app/efs}")
    private String efsBasePath;

    @Value("${aws.s3.bucket:bucket-sesion1}")
    private String bucketName;

    public TicketService(TicketRepository ticketRepository, S3Client s3Client, TicketProducer ticketProducer) {
        this.ticketRepository = ticketRepository;
        this.s3Client = s3Client;
        this.ticketProducer = ticketProducer;
    }

    /**
     * Genera el ticket y envia sus datos a la cola 1.
     * Si algo falla (generacion o publicacion), el ticket se envia a la cola 2 (errores).
     */
    public Ticket generarTicket(TicketRequest request) {
        Ticket ticket;
        try {
            ticket = crearTicket(request);
        } catch (Exception e) {
            ticketProducer.enviarACola2("GENERACION", e.getMessage(), ticketProducer.toJson(request));
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Fallo la generacion del ticket; se envio a la cola 2 (errores): " + e.getMessage());
        }

        TicketMensaje mensaje = TicketMensaje.desde(ticket);
        try {
            ticketProducer.enviarACola1(mensaje);
        } catch (Exception e) {
            ticketProducer.enviarACola2("PUBLICACION_COLA1", e.getMessage(), ticketProducer.toJson(mensaje));
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El ticket se creo pero no se pudo publicar en la cola 1; se envio a la cola 2 (errores)");
        }
        return ticket;
    }

    private Ticket crearTicket(TicketRequest request) throws IOException {
        Ticket ticket = new Ticket();
        ticket.setCodigoTicket(request.getCodigoTicket());
        ticket.setEventoId(request.getEventoId());
        ticket.setUsuarioId(request.getUsuarioId());
        ticket.setPrecio(request.getPrecio());

        // 1. Guardar temporalmente en EFS
        File efsDir = new File(efsBasePath);
        if (!efsDir.exists()) {
            efsDir.mkdirs();
        }

        String nombreArchivo = request.getCodigoTicket() + ".pdf";
        File archivoLocal = new File(efsDir, nombreArchivo);

        generarPdfLocal(archivoLocal, ticket);
        ticket.setRutaEfs(archivoLocal.getAbsolutePath());

        // 2. Definir ruta exacta requerida en S3: /{eventoId}/{usuarioId}/{ticketId}.pdf
        String s3Key = request.getEventoId() + "/" + request.getUsuarioId() + "/" + nombreArchivo;
        subirArchivoS3(archivoLocal, s3Key);
        ticket.setS3Key(s3Key);

        return ticketRepository.save(ticket);
    }

    public void subirTicketManualAS3(Long ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket no encontrado: " + ticketId));

        File archivoLocal = new File(ticket.getRutaEfs());
        if (!archivoLocal.exists()) {
            throw new RuntimeException("El ticket físico no existe en el almacenamiento EFS temporal");
        }
        subirArchivoS3(archivoLocal, ticket.getS3Key());
    }

    private void generarPdfLocal(File destino, Ticket ticket) {
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, new FileOutputStream(destino));
            document.open();
            document.add(new Paragraph("=========================================="));
            document.add(new Paragraph("           TICKET DE EVENTO               "));
            document.add(new Paragraph("=========================================="));
            document.add(new Paragraph("Código: " + ticket.getCodigoTicket()));
            document.add(new Paragraph("Evento ID: " + ticket.getEventoId()));
            document.add(new Paragraph("Usuario ID: " + ticket.getUsuarioId()));
            document.add(new Paragraph("Precio: $" + ticket.getPrecio()));
            if (ticket.getEstado() != null) {
                document.add(new Paragraph("Estado: " + ticket.getEstado()));
            }
            document.add(new Paragraph("Fecha: " + java.time.LocalDateTime.now()));
            document.add(new Paragraph("=========================================="));
        } catch (Exception e) {
            throw new RuntimeException("Error al generar el PDF del ticket", e);
        } finally {
            document.close();
        }
    }

    private void subirArchivoS3(File archivo, String key) {
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType("application/pdf")
                .build();

        s3Client.putObject(putObjectRequest, RequestBody.fromFile(archivo));
    }

    public byte[] descargarTicketBytes(Long ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket no encontrado: " + ticketId));

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(ticket.getS3Key())
                .build();

        ResponseBytes<GetObjectResponse> s3Object = s3Client.getObjectAsBytes(getObjectRequest);
        return s3Object.asByteArray();
    }

    private static final List<String> ESTADOS_VALIDOS = List.of("RESERVADO", "PAGADO", "CANCELADO");

    /**
     * Modifica un ticket. El orden de las etapas evita dejar datos inconsistentes:
     * 1) EFS (se regenera el PDF)  2) S3 (se sube el nuevo objeto)  3) base de datos (ultima).
     * Cada etapa informa con claridad cual fallo; la base de datos solo cambia si EFS y S3 fueron correctos.
     */
    public Ticket modificarTicket(Long id, Ticket detalles) {
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket no encontrado: " + id));

        // Validaciones de entrada (400)
        if (detalles.getEstado() == null && detalles.getPrecio() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debe enviar al menos el estado o el precio");
        }
        String nuevoEstado = ticket.getEstado();
        if (detalles.getEstado() != null) {
            nuevoEstado = detalles.getEstado().trim().toUpperCase();
            if (!ESTADOS_VALIDOS.contains(nuevoEstado)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Estado invalido: " + detalles.getEstado() + ". Valores permitidos: " + ESTADOS_VALIDOS);
            }
        }
        java.math.BigDecimal nuevoPrecio = ticket.getPrecio();
        if (detalles.getPrecio() != null) {
            if (detalles.getPrecio().signum() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El precio no puede ser negativo");
            }
            nuevoPrecio = detalles.getPrecio();
        }

        // Copia con los valores nuevos: la entidad real no se toca hasta que EFS y S3 terminen bien
        Ticket actualizado = new Ticket();
        actualizado.setCodigoTicket(ticket.getCodigoTicket());
        actualizado.setEventoId(ticket.getEventoId());
        actualizado.setUsuarioId(ticket.getUsuarioId());
        actualizado.setPrecio(nuevoPrecio);
        actualizado.setEstado(nuevoEstado);

        // Etapa 1: escritura en EFS
        File archivo;
        try {
            archivo = (ticket.getRutaEfs() != null && !ticket.getRutaEfs().isBlank())
                    ? new File(ticket.getRutaEfs())
                    : new File(efsBasePath, ticket.getCodigoTicket() + ".pdf");
            File carpeta = archivo.getParentFile();
            if (carpeta != null && !carpeta.exists() && !carpeta.mkdirs()) {
                throw new IOException("No se pudo crear la carpeta " + carpeta);
            }
            generarPdfLocal(archivo, actualizado);
            if (!archivo.exists() || archivo.length() == 0) {
                throw new IOException("El archivo no quedo escrito en " + archivo);
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "[ETAPA EFS] Fallo la escritura del PDF en EFS: " + causa(e) + ". No se modifico S3 ni la base de datos.", e);
        }

        // Etapa 2: subida del nuevo objeto a S3
        try {
            subirArchivoS3(archivo, ticket.getS3Key());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "[ETAPA S3] Fallo la subida del nuevo objeto a S3: " + causa(e)
                            + ". El PDF se regenero en EFS, pero la base de datos no se modifico.", e);
        }

        // Etapa 3: actualizacion de la base de datos (solo si EFS y S3 fueron correctos)
        try {
            ticket.setEstado(nuevoEstado);
            ticket.setPrecio(nuevoPrecio);
            ticket.setRutaEfs(archivo.getAbsolutePath());
            return ticketRepository.save(ticket);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "[ETAPA BD] Fallo la actualizacion en la base de datos: " + causa(e)
                            + ". El PDF ya se actualizo en EFS y S3; reintentar la modificacion.", e);
        }
    }

    /**
     * Elimina un ticket de S3, EFS y base de datos. Cada etapa informa su error y la operacion
     * es repetible: si falla a la mitad, se puede volver a llamar. Despues de borrar en S3 se
     * verifica de forma explicita que el objeto ya no exista.
     */
    public Map<String, Object> eliminarTicket(Long id) {
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket no encontrado: " + id));

        // Etapa 1: eliminar de S3
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucketName).key(ticket.getS3Key()).build());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "[ETAPA S3] No se pudo eliminar el objeto " + ticket.getS3Key() + " de S3: " + causa(e)
                            + ". No se elimino nada mas; se puede reintentar.", e);
        }

        // Verificacion posterior: el objeto ya no debe existir en S3
        verificarObjetoEliminadoEnS3(ticket.getS3Key());

        // Etapa 2: eliminar de EFS
        boolean existiaEnEfs;
        try {
            Path path = Paths.get(ticket.getRutaEfs());
            existiaEnEfs = Files.deleteIfExists(path);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "[ETAPA EFS] El objeto se elimino de S3, pero fallo el borrado en EFS: " + causa(e)
                            + ". La base de datos no se modifico; se puede reintentar.", e);
        }

        // Etapa 3: eliminar de la base de datos
        try {
            ticketRepository.delete(ticket);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "[ETAPA BD] Se elimino de S3 y EFS, pero fallo el borrado en la base de datos: " + causa(e)
                            + ". Se puede reintentar.", e);
        }

        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("mensaje", "Ticket eliminado correctamente de S3, EFS y base de datos");
        resultado.put("ticketId", id);
        resultado.put("s3Key", ticket.getS3Key());
        resultado.put("s3Eliminado", true);
        resultado.put("s3VerificadoSinObjeto", true);
        resultado.put("efsEliminado", existiaEnEfs);
        resultado.put("bdEliminado", true);
        return resultado;
    }

    /** Comprueba con HEAD que el objeto ya no existe en S3; si aun existe, lanza un error. */
    private void verificarObjetoEliminadoEnS3(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder().bucket(bucketName).key(key).build());
        } catch (NoSuchKeyException e) {
            return; // 404: el objeto ya no existe
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return;
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "[ETAPA S3] No se pudo verificar la eliminacion de " + key + " en S3: " + causa(e), e);
        }
        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "[ETAPA S3] Verificacion fallida: el objeto " + key + " sigue existiendo en S3 despues de eliminarlo. "
                        + "No se elimino de EFS ni de la base de datos.");
    }

    private String causa(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }

    public List<Ticket> buscarPorEvento(String eventoId) {
        return ticketRepository.findByEventoId(eventoId);
    }

    public List<Ticket> buscarPorUsuario(String usuarioId) {
        return ticketRepository.findByUsuarioId(usuarioId);
    }

    public EstadisticasEventoDTO obtenerEstadisticas(String eventoId) {
        return ticketRepository.obtenerEstadisticasPorEvento(eventoId);
    }

    public byte[] descargarZip(List<Ticket> tickets) throws IOException {
        if (tickets.isEmpty()) {
            throw new RuntimeException("No hay tickets para descargar");
        }
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            for (Ticket t : tickets) {
                byte[] pdf = s3Client.getObjectAsBytes(GetObjectRequest.builder()
                        .bucket(bucketName).key(t.getS3Key()).build()).asByteArray();
                zip.putNextEntry(new ZipEntry(t.getS3Key()));
                zip.write(pdf);
                zip.closeEntry();
            }
        }
        return salida.toByteArray();
    }
}
