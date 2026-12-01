package com.example.backEnd.repository;

import com.example.backEnd.model.Pedido;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    @EntityGraph(attributePaths = {"productos", "productos.producto"})
    @Override
    List<Pedido> findAll();

    @EntityGraph(attributePaths = {"productos", "productos.producto"})
    List<Pedido> findByUsuarioOrderByIdDesc(String usuario);

    @EntityGraph(attributePaths = {"productos", "productos.producto"})
    List<Pedido> findByUsuarioIgnoreCaseOrderByIdDesc(String usuario);

    @EntityGraph(attributePaths = {"productos", "productos.producto"})
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> findByIdWithProducts(@Param("id") Long id);
    boolean existsByCliente_Id(Long clienteId);
    boolean existsByUsuarioIgnoreCase(String username);
}