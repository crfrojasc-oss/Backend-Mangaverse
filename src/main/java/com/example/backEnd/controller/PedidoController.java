package com.example.backEnd.controller;

import com.example.backEnd.model.ItemPedido;
import com.example.backEnd.model.Pedido;
import com.example.backEnd.model.Producto;
import com.example.backEnd.repository.PedidoRepository;
import com.example.backEnd.repository.ProductoRepository;
import com.example.backEnd.repository.UsuarioRepository;
import com.example.backEnd.service.CuponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/pedidos")
@Tag(name = "Pedidos", description = "Gestión de compras, historial de pedidos y descuento de inventario")
public class PedidoController {

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CuponService cuponService;

    public PedidoController(PedidoRepository pedidoRepository,
                            ProductoRepository productoRepository,
                            UsuarioRepository usuarioRepository,
                            CuponService cuponService) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
        this.cuponService = cuponService;
    }

    @GetMapping
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Listar todos los pedidos", description = "Obtiene el historial completo de ventas (ADMIN)")
    public List<Pedido> getTodosLosPedidos() {
        return pedidoRepository.findAll();
    }

    @GetMapping("/usuario/{username}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Listar pedidos por usuario", description = "Obtiene las compras realizadas por un cliente específico")
    public ResponseEntity<?> getPedidosPorUsuario(
            @PathVariable String username,
            @AuthenticationPrincipal UserDetails authenticatedUser) {
        boolean esAdmin = authenticatedUser.getAuthorities()
                .contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        if (!esAdmin && !authenticatedUser.getUsername().equalsIgnoreCase(username)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "No tienes permiso para consultar estos pedidos"));
        }
        return ResponseEntity.ok(pedidoRepository.findByUsuarioIgnoreCaseOrderByIdDesc(username));
    }

    @PostMapping
    @Transactional
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Registrar un nuevo pedido", description = "Crea la orden de compra, enlaza sus ítems y descuenta el stock en MySQL")
    public ResponseEntity<?> crearPedido(
            @RequestBody Pedido pedido,
            @AuthenticationPrincipal UserDetails authenticatedUser) {
        if (pedido.getProductos() == null || pedido.getProductos().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El pedido no contiene productos"));
        }
        if (isBlank(pedido.getDireccion()) || isBlank(pedido.getRegion())
                || isBlank(pedido.getTelefono()) || isBlank(pedido.getRut())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Dirección, región, teléfono y RUT son obligatorios"));
        }
        if (!telefonoValido(pedido.getTelefono()) || !rutValido(pedido.getRut())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "El teléfono o el RUT no tienen un formato válido"));
        }

        Map<Long, Producto> productos = new LinkedHashMap<>();
        Map<Long, Integer> cantidadesPorProducto = new HashMap<>();
        for (ItemPedido item : pedido.getProductos()) {
            if (item == null || item.getProducto() == null || item.getProducto().getId() == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Cada producto debe incluir un identificador válido"));
            }
            if (item.getCantidad() == null || item.getCantidad() <= 0) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "La cantidad de cada producto debe ser mayor que cero"));
            }

            Long productoId = item.getProducto().getId();
            Producto producto = productos.get(productoId);
            if (producto == null) {
                producto = productoRepository.findByIdForUpdate(productoId).orElse(null);
                if (producto == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(Map.of("error", "No existe el producto con ID " + productoId));
                }
                productos.put(productoId, producto);
            }
            if (producto.getPrecio() == null || producto.getPrecio() < 0) {
                return ResponseEntity.unprocessableContent()
                        .body(Map.of("error", "El producto tiene un precio inválido"));
            }
            try {
                cantidadesPorProducto.merge(productoId, item.getCantidad(), Math::addExact);
            } catch (ArithmeticException exception) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "La cantidad solicitada es demasiado grande"));
            }
        }

        for (Map.Entry<Long, Producto> entrada : productos.entrySet()) {
            int stock = entrada.getValue().getStock() == null ? 0 : entrada.getValue().getStock();
            if (cantidadesPorProducto.get(entrada.getKey()) > stock) {
                return ResponseEntity.unprocessableContent()
                        .body(Map.of("error", "Stock insuficiente para " + entrada.getValue().getTitulo()));
            }
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        for (ItemPedido item : pedido.getProductos()) {
            item.setPedido(pedido);
            Producto producto = productos.get(item.getProducto().getId());
            BigDecimal precioOriginal = BigDecimal.valueOf(producto.getPrecio());
            boolean tieneDescuento = Boolean.TRUE.equals(producto.getOfertaActiva())
                    && producto.getDescuentoPorcentaje() != null
                    && producto.getDescuentoPorcentaje() > 0
                    && producto.getDescuentoPorcentaje() < 100;
            BigDecimal precio = tieneDescuento
                    ? precioOriginal.multiply(BigDecimal.valueOf(100 - producto.getDescuentoPorcentaje()))
                            .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                    : precioOriginal;

            item.setProducto(producto);
            item.setNombre(producto.getTitulo() != null ? producto.getTitulo() : producto.getNombre());
            item.setImagen(producto.getImagen() != null ? producto.getImagen() : producto.getImg());
            item.setPrecio(precio.doubleValue());
            item.setPrecioOriginal(tieneDescuento ? precioOriginal.doubleValue() : null);
            subtotal = subtotal.add(precio.multiply(BigDecimal.valueOf(item.getCantidad())));
        }

        BigDecimal envio = subtotal.signum() > 0 ? BigDecimal.valueOf(3000) : BigDecimal.ZERO;
        CuponService.CouponDiscount descuento = null;
        if (pedido.getCodigoCupon() != null && !pedido.getCodigoCupon().isBlank()) {
            try {
                descuento = cuponService.calcularDescuento(pedido.getCodigoCupon(), subtotal);
            } catch (IllegalArgumentException exception) {
                return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
            }
        }

        for (Map.Entry<Long, Producto> entrada : productos.entrySet()) {
            Producto producto = entrada.getValue();
            int stock = producto.getStock() == null ? 0 : producto.getStock();
            producto.setStock(stock - cantidadesPorProducto.get(entrada.getKey()));
        }

        pedido.setId(null);
        pedido.setUsuario(authenticatedUser.getUsername());
        pedido.setCliente(usuarioRepository.findByUsernameIgnoreCase(authenticatedUser.getUsername())
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado ya no existe")));
        pedido.setFecha(LocalDate.now());
        pedido.setEstado("Pendiente");
        pedido.setProductos(new ArrayList<>(pedido.getProductos()));
        pedido.setSubtotal(subtotal.doubleValue());
        pedido.setEnvio(envio.doubleValue());
        BigDecimal totalDescuento = descuento == null ? BigDecimal.ZERO : descuento.descuento();
        pedido.setDescuento(totalDescuento.doubleValue());
        pedido.setCodigoCupon(descuento == null ? null : descuento.codigo());
        pedido.setTotal(subtotal.add(envio).subtract(totalDescuento).doubleValue());

        Pedido guardado = pedidoRepository.save(pedido);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    @PutMapping("/{id}/estado")
    @Transactional
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualizar estado del pedido", description = "Permite al administrador cambiar el estado (ej. Enviado, Entregado)")
    public ResponseEntity<?> actualizarEstado(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String estado = body == null ? null : body.get("estado");
        Set<String> estadosPermitidos = Set.of("Pendiente", "Procesando", "Enviado", "Entregado", "Cancelado");
        if (estado == null || !estadosPermitidos.contains(estado)) {
            return ResponseEntity.badRequest().body(Map.of("error", "El estado del pedido no es válido"));
        }
        Pedido pedido = pedidoRepository.findByIdWithProducts(id).orElse(null);
        if (pedido == null) {
            return ResponseEntity.notFound().build();
        }
        if ("Cancelado".equals(pedido.getEstado()) && !"Cancelado".equals(estado)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Un pedido cancelado no se puede reactivar"));
        }
        if (!"Cancelado".equals(pedido.getEstado()) && "Cancelado".equals(estado)) {
            Map<Long, Integer> cantidadesPorProducto = new HashMap<>();
            Map<Long, Producto> productos = new LinkedHashMap<>();
            for (ItemPedido item : pedido.getProductos()) {
                if (item.getProducto() == null || item.getProducto().getId() == null
                        || item.getCantidad() == null || item.getCantidad() <= 0) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", "No se puede restaurar el inventario de este pedido"));
                }
                Long productoId = item.getProducto().getId();
                try {
                    cantidadesPorProducto.merge(productoId, item.getCantidad(), Math::addExact);
                } catch (ArithmeticException exception) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", "La cantidad de este pedido no se puede restaurar"));
                }
                if (productos.containsKey(productoId)) {
                    continue;
                }
                Producto producto = productoRepository.findByIdForUpdate(productoId).orElse(null);
                if (producto == null) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", "No se puede restaurar un producto que ya no existe"));
                }
                productos.put(productoId, producto);
            }
            Map<Long, Integer> stockActualizado = new HashMap<>();
            for (Map.Entry<Long, Producto> entrada : productos.entrySet()) {
                int stock = entrada.getValue().getStock() == null ? 0 : entrada.getValue().getStock();
                try {
                    stockActualizado.put(entrada.getKey(),
                            Math.addExact(stock, cantidadesPorProducto.get(entrada.getKey())));
                } catch (ArithmeticException exception) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", "El inventario resultante supera el límite permitido"));
                }
            }
            for (Map.Entry<Long, Producto> entrada : productos.entrySet()) {
                entrada.getValue().setStock(stockActualizado.get(entrada.getKey()));
            }
        }
        pedido.setEstado(estado);
        return ResponseEntity.ok(pedidoRepository.save(pedido));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private boolean telefonoValido(String telefono) {
        String digitos = telefono.replaceAll("\\D", "");
        return digitos.length() == 9 || (digitos.length() == 11 && digitos.startsWith("56"));
    }

    private boolean rutValido(String rut) {
        String limpio = rut.replaceAll("[.\\s-]", "").toUpperCase();
        if (!limpio.matches("\\d{7,8}[0-9K]")) {
            return false;
        }

        String cuerpo = limpio.substring(0, limpio.length() - 1);
        char digitoIngresado = limpio.charAt(limpio.length() - 1);
        int suma = 0;
        int multiplicador = 2;
        for (int indice = cuerpo.length() - 1; indice >= 0; indice--) {
            suma += Character.digit(cuerpo.charAt(indice), 10) * multiplicador;
            multiplicador = multiplicador == 7 ? 2 : multiplicador + 1;
        }

        int resultado = 11 - suma % 11;
        char digitoCalculado = resultado == 11 ? '0' : resultado == 10 ? 'K' : (char) ('0' + resultado);
        return digitoIngresado == digitoCalculado;
    }
}