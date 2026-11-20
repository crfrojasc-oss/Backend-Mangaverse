package com.example.backEnd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.example.backEnd.model.Producto;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, Long> {

}
