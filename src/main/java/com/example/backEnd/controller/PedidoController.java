package com.example.backEnd.controller;

import com.example.backEnd.model.ItemPedido;
import com.example.backEnd.model.Pedido;
import com.example.backEnd.model.Producto;
import com.example.backEnd.repository.PedidoRepository;
import com.example.backEnd.repository.ProductoRepository;
import com.example.backEnd.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pedidos")
@CrossOrigin(origins = "http://localhost:5173")
@Tag(name = "Pedidos", description = "Gestión de compras, historial de pedidos y descuento de inventario")
public class PedidoController {

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;

    public PedidoController(PedidoRepository pedidoRepository,
                            ProductoRepository productoRepository,
                            UsuarioRepository usuarioRepository) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping
    @Operation(summary = "Listar todos los pedidos", description = "Obtiene el historial completo de ventas (ADMIN)")
    public List<Pedido> getTodosLosPedidos() {
        return pedidoRepository.findAll();
    }

    @GetMapping("/usuario/{username}")
    @Operation(summary = "Listar pedidos por usuario", description = "Obtiene las compras realizadas por un cliente específico")
    public List<Pedido> getPedidosPorUsuario(@PathVariable String username) {
        return pedidoRepository.findByUsuarioOrderByIdDesc(username);
    }

    @PostMapping
    @Transactional
    @Operation(summary = "Registrar un nuevo pedido", description = "Crea la orden de compra, enlaza sus ítems y descuenta el stock en MySQL")
    public ResponseEntity<?> crearPedido(@RequestBody Pedido pedido) {
        if (pedido.getProductos() == null || pedido.getProductos().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El pedido no contiene productos"));
        }

        if (pedido.getFecha() == null) {
            pedido.setFecha(LocalDate.now());
        }
        if (pedido.getEstado() == null || pedido.getEstado().isBlank()) {
            pedido.setEstado("Completado");
        }

        // Si el usuario existe registrado en BD, lo vinculamos
        if (pedido.getUsuario() != null && !pedido.getUsuario().isBlank()) {
            usuarioRepository.findByUsername(pedido.getUsuario())
                    .ifPresent(pedido::setCliente);
        }

        // Enlazar cada item al pedido y descontar stock en la BD
        for (ItemPedido item : pedido.getProductos()) {
            item.setPedido(pedido);

            Producto productoDb = null;
            if (item.getProducto() != null && item.getProducto().getId() != null) {
                productoDb = productoRepository.findById(item.getProducto().getId()).orElse(null);
            }
            if (productoDb == null && item.getNombre() != null) {
                productoDb = productoRepository.findAll().stream()
                        .filter(p -> item.getNombre().equalsIgnoreCase(p.getTitulo())
                                  || item.getNombre().equalsIgnoreCase(p.getNombre()))
                        .findFirst()
                        .orElse(null);
            }

            if (productoDb != null) {
                int stockActual = productoDb.getStock() != null ? productoDb.getStock() : 0;
                int cantidadComprada = item.getCantidad() != null ? item.getCantidad() : 1;
                productoDb.setStock(Math.max(stockActual - cantidadComprada, 0));
                productoRepository.save(productoDb);
                item.setProducto(productoDb);
            }
        }

        if (pedido.getTotal() == null) {
            double sub = pedido.getSubtotal() != null ? pedido.getSubtotal() : 0.0;
            double env = pedido.getEnvio() != null ? pedido.getEnvio() : 0.0;
            double desc = pedido.getDescuento() != null ? pedido.getDescuento() : 0.0;
            pedido.setTotal(Math.max(sub + env - desc, 0.0));
        }

        Pedido guardado = pedidoRepository.save(pedido);
        return ResponseEntity.ok(guardado);
    }

    @PutMapping("/{id}/estado")
    @Operation(summary = "Actualizar estado del pedido", description = "Permite al administrador cambiar el estado (ej. Enviado, Entregado)")
    public ResponseEntity<Pedido> actualizarEstado(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return pedidoRepository.findById(id)
                .map(pedido -> {
                    if (body.containsKey("estado")) {
                        pedido.setEstado(body.get("estado"));
                    }
                    return ResponseEntity.ok(pedidoRepository.save(pedido));
                })
                .orElse(ResponseEntity.notFound().build());
    }
}