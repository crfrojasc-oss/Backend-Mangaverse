package com.example.backEnd.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backEnd.model.Producto;
import com.example.backEnd.repository.ProductoRepository;

@RestController
@RequestMapping("/api/productos")
@CrossOrigin (origins = "http://localhost:5173")
public class ProductoController {

    @Autowired 
    private ProductoRepository productoRepository;

    @GetMapping
    public List<Producto> getProductos() {
        return productoRepository.findAll();
    }

    @PostMapping
    public Producto postProducto(@RequestBody Producto prod) {
        return productoRepository.save(prod);
    }

    @GetMapping ("/{id}")
    public ResponseEntity<Producto> getProducto(@PathVariable Long id) {
        return productoRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

}
