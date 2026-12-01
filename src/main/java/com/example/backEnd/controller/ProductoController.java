package com.example.backEnd.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backEnd.model.Producto;
import com.example.backEnd.repository.ProductoRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/productos")
@Tag(name = "Productos", description = "Endpoints CRUD para la gestión del catálogo de mangas")
public class ProductoController {

    private final ProductoRepository productoRepository;

    public ProductoController(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @GetMapping
    @Operation(summary = "Listar todos los productos", description = "Obtiene la lista completa de mangas disponibles en la base de datos")
    public List<Producto> getProductos() {
        return productoRepository.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener producto por ID", description = "Busca un manga específico mediante su identificador único")
    public ResponseEntity<Producto> getProducto(@PathVariable Long id) {
        return productoRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Crear un nuevo producto", description = "Registra un nuevo manga en el catálogo (Requiere rol ADMIN)")
    public ResponseEntity<Producto> postProducto(@RequestBody Producto prod) {
        if (!productoValido(prod)) {
            return ResponseEntity.badRequest().build();
        }
        prod.setId(null);
        if (prod.getNombre() == null || prod.getNombre().isBlank()) {
            prod.setNombre(prod.getTitulo());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(productoRepository.save(prod));
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualizar un producto", description = "Modifica los datos de un manga existente según su ID (Requiere rol ADMIN)")
    public ResponseEntity<Producto> putProducto(@PathVariable Long id, @RequestBody Producto prodActualizado) {
        if (!productoValido(prodActualizado)) {
            return ResponseEntity.badRequest().build();
        }
        return productoRepository.findById(id)
                .map(prod -> {
                    prod.setNombre(prodActualizado.getNombre() == null || prodActualizado.getNombre().isBlank()
                            ? prodActualizado.getTitulo()
                            : prodActualizado.getNombre());
                    prod.setTitulo(prodActualizado.getTitulo());
                    prod.setPrecio(prodActualizado.getPrecio());
                    prod.setGenero(prodActualizado.getGenero());
                    prod.setEditorial(prodActualizado.getEditorial());
                    prod.setAutor(prodActualizado.getAutor());
                    prod.setDescripcion(prodActualizado.getDescripcion());
                    prod.setImg(prodActualizado.getImg());
                    prod.setImagen(prodActualizado.getImagen());
                    prod.setStock(prodActualizado.getStock());
                    prod.setOfertaActiva(prodActualizado.getOfertaActiva());
                    prod.setDescuentoPorcentaje(prodActualizado.getDescuentoPorcentaje());
                    prod.setMasVendido(prodActualizado.getMasVendido());
                    prod.setOrdenMasVendido(prodActualizado.getOrdenMasVendido());
                    prod.setDestacadoCarrusel(prodActualizado.getDestacadoCarrusel());
                    prod.setOrdenCarrusel(prodActualizado.getOrdenCarrusel());
                    prod.setGeneroEntidad(prodActualizado.getGeneroEntidad());
                    return ResponseEntity.ok(productoRepository.save(prod));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    private boolean productoValido(Producto producto) {
        return producto != null
                && producto.getTitulo() != null
                && !producto.getTitulo().isBlank()
                && producto.getPrecio() != null
                && producto.getPrecio() >= 0
                && producto.getStock() != null
                && producto.getStock() >= 0
                && (!Boolean.TRUE.equals(producto.getOfertaActiva())
                    || (producto.getDescuentoPorcentaje() != null
                        && producto.getDescuentoPorcentaje() > 0
                        && producto.getDescuentoPorcentaje() < 100));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Eliminar un producto", description = "Elimina un manga del catálogo por su ID (Requiere rol ADMIN)")
    public ResponseEntity<?> deleteProducto(@PathVariable Long id) {
        if (productoRepository.findByIdForUpdate(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (productoRepository.countOrderReferences(id) > 0
                || productoRepository.countCartReferences(id) > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(java.util.Map.of("error", "No se puede eliminar un producto asociado a pedidos o carritos"));
        }
        productoRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}