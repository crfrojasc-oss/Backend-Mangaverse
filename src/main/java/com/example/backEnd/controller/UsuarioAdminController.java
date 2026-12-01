package com.example.backEnd.controller;

import com.example.backEnd.dto.AdminUserResponse;
import com.example.backEnd.dto.ProfileUpdateRequest;
import com.example.backEnd.model.Usuario;
import com.example.backEnd.repository.CarritoRepository;
import com.example.backEnd.repository.PedidoRepository;
import com.example.backEnd.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/usuarios")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Administración de usuarios", description = "Gestión segura de cuentas de clientes (ADMIN)")
public class UsuarioAdminController {

    private final UsuarioRepository usuarioRepository;
    private final PedidoRepository pedidoRepository;
    private final CarritoRepository carritoRepository;

    public UsuarioAdminController(
            UsuarioRepository usuarioRepository,
            PedidoRepository pedidoRepository,
            CarritoRepository carritoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.pedidoRepository = pedidoRepository;
        this.carritoRepository = carritoRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Listar cuentas", description = "Lista usuarios sin exponer contraseñas")
    public List<AdminUserResponse> listar() {
        return usuarioRepository.findAllByOrderByIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @PutMapping("/{id}")
    @Transactional
    @Operation(summary = "Actualizar datos de cliente", description = "Actualiza datos de perfil sin cambiar alias o rol")
    public ResponseEntity<?> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody ProfileUpdateRequest request) {
        Usuario usuario = usuarioRepository.findById(id).orElse(null);
        if (usuario == null) {
            return ResponseEntity.notFound().build();
        }
        if (!esCliente(usuario)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Las cuentas administrativas no se pueden editar desde esta pantalla."));
        }

        usuario.setNombre(request.nombre().trim());
        usuario.setApellido(request.apellido().trim());
        usuario.setEmail(request.email().trim());
        usuario.setFecha(request.fecha());
        return ResponseEntity.ok(toResponse(usuarioRepository.save(usuario)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Operation(summary = "Eliminar cuenta de cliente", description = "Elimina clientes sin pedidos; conserva el historial de compra")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        Usuario usuario = usuarioRepository.findById(id).orElse(null);
        if (usuario == null) {
            return ResponseEntity.notFound().build();
        }
        if (!esCliente(usuario)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Las cuentas administrativas no se pueden eliminar."));
        }
        if (pedidoRepository.existsByCliente_Id(id) || pedidoRepository.existsByUsuarioIgnoreCase(usuario.getUsername())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "No se puede eliminar una cuenta con pedidos asociados."));
        }
        carritoRepository.findByUsuario_Id(id).ifPresent(carritoRepository::delete);
        usuarioRepository.delete(usuario);
        return ResponseEntity.noContent().build();
    }

    private boolean esCliente(Usuario usuario) {
        return usuario.getRol() == null || "CLIENTE".equalsIgnoreCase(
                usuario.getRol().replaceFirst("^ROLE_", ""));
    }

    private AdminUserResponse toResponse(Usuario usuario) {
        String rol = usuario.getRol() == null || usuario.getRol().isBlank()
                ? "CLIENTE"
                : usuario.getRol().toUpperCase(Locale.ROOT).replaceFirst("^ROLE_", "");
        return new AdminUserResponse(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getEmail(),
                usuario.getFecha(),
                rol);
    }
}
