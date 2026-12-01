package com.example.backEnd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.example.backEnd.model.Producto;
import jakarta.persistence.LockModeType;

import java.util.Optional;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> findByIdForUpdate(@Param("id") Long id);

    @Query("select count(i) from ItemPedido i where i.producto.id = :id")
    long countOrderReferences(@Param("id") Long id);

    @Query("select count(i) from ItemCarrito i where i.producto.id = :id")
    long countCartReferences(@Param("id") Long id);
}
