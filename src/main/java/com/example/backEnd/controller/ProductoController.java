package com.example.backEnd.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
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
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/productos")
@CrossOrigin(origins = "http://localhost:5173")
@Tag(name = "Productos", description = "Endpoints CRUD para la gestión del catálogo de mangas")
public class ProductoController {

    @Autowired
    private ProductoRepository productoRepository;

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
    @Operation(summary = "Crear un nuevo producto", description = "Registra un nuevo manga en el catálogo (Requiere rol ADMIN)")
    public Producto postProducto(@RequestBody Producto prod) {
        return productoRepository.save(prod);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar un producto", description = "Modifica los datos de un manga existente según su ID (Requiere rol ADMIN)")
    public ResponseEntity<Producto> putProducto(@PathVariable Long id, @RequestBody Producto prodActualizado) {
        return productoRepository.findById(id)
                .map(prod -> {
                    prod.setNombre(prodActualizado.getNombre());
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

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un producto", description = "Elimina un manga del catálogo por su ID (Requiere rol ADMIN)")
    public ResponseEntity<Void> deleteProducto(@PathVariable Long id) {
        if (!productoRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        productoRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}