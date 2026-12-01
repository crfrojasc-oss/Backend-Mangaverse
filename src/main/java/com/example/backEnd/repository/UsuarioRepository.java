package com.example.backEnd.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.backEnd.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    java.util.Optional<Usuario> findByUsername(String username);
    java.util.Optional<Usuario> findByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
    java.util.List<Usuario> findAllByOrderByIdAsc();
}
