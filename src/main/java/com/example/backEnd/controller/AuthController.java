package com.example.backEnd.controller;

import com.example.backEnd.dto.LoginRequest;
import com.example.backEnd.dto.AccountProfileResponse;
import com.example.backEnd.dto.PasswordChangeRequest;
import com.example.backEnd.dto.ProfileUpdateRequest;
import com.example.backEnd.dto.RegisterRequest;
import com.example.backEnd.model.Usuario;
import com.example.backEnd.repository.UsuarioRepository;
import com.example.backEnd.security.JwtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Endpoints de inicio de sesión y registro con JWT")
public class AuthController {

    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;

    public AuthController(UserDetailsService userDetailsService,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService,
                          UsuarioRepository usuarioRepository) {
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión", description = "Valida credenciales y devuelve el token JWT junto al rol del usuario")
    public ResponseEntity<?> login(@Valid @RequestBody(required = false) LoginRequest loginRequest) {
        if (loginRequest == null || loginRequest.username() == null || loginRequest.username().isBlank()
                || loginRequest.password() == null || loginRequest.password().isBlank()
                || loginRequest.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            return ResponseEntity.badRequest().body(Map.of("error", "Usuario y contraseña son obligatorios"));
        }

        UserDetails userDetails;
        try {
            userDetails = userDetailsService.loadUserByUsername(loginRequest.username().trim());
        } catch (UsernameNotFoundException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Credenciales no válidas"));
        }

        if (!passwordEncoder.matches(loginRequest.password(), userDetails.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Credenciales no válidas"));
        }

        String rol = userDetails.getAuthorities().stream()
                .findFirst()
                .map(authority -> authority.getAuthority().replace("ROLE_", ""))
                .orElse("CLIENTE");
        String token = jwtService.generateToken(userDetails.getUsername());
        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", userDetails.getUsername(),
                "rol", rol
        ));
    }

    @PostMapping("/refresh")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Renovar JWT", description = "Emite un JWT nuevo a partir de una sesión aún válida")
    public ResponseEntity<?> refreshToken(@AuthenticationPrincipal UserDetails authenticatedUser) {
        return ResponseEntity.ok(Map.of(
                "token", jwtService.generateToken(authenticatedUser.getUsername())));
    }

    @PostMapping("/register")
    @Operation(summary = "Registrar cliente", description = "Crea un nuevo usuario con rol CLIENTE y contraseña encriptada")
    public ResponseEntity<?> register(@Valid @RequestBody(required = false) RegisterRequest request) {
        if (request == null || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().length() < 8
                || request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Usuario y contraseña de al menos 8 caracteres son obligatorios"));
        }

        String username = request.username().trim();
        if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "El nombre de usuario ya existe"));
        }

        Usuario nuevoUsuario = new Usuario();
        nuevoUsuario.setUsername(username);
        nuevoUsuario.setPassword(passwordEncoder.encode(request.password()));
        nuevoUsuario.setRol("CLIENTE");
        nuevoUsuario.setEmail(request.email());
        nuevoUsuario.setNombre(request.nombre());
        nuevoUsuario.setApellido(request.apellido());
        nuevoUsuario.setFecha(request.fecha());
        usuarioRepository.save(nuevoUsuario);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensaje", "Usuario registrado exitosamente"));
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Obtener el perfil autenticado", description = "Devuelve los datos de la cuenta actual sin exponer la contraseña")
    public ResponseEntity<AccountProfileResponse> getProfile(
            @AuthenticationPrincipal UserDetails authenticatedUser) {
        return usuarioRepository.findByUsernameIgnoreCase(authenticatedUser.getUsername())
                .map(usuario -> ResponseEntity.ok(toProfileResponse(usuario)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    @Transactional
    @Operation(summary = "Actualizar el perfil autenticado", description = "Actualiza nombre, apellido, correo y fecha de nacimiento")
    public ResponseEntity<?> updateProfile(
            @AuthenticationPrincipal UserDetails authenticatedUser,
            @Valid @RequestBody ProfileUpdateRequest request) {
        Usuario usuario = usuarioRepository.findByUsernameIgnoreCase(authenticatedUser.getUsername())
                .orElse(null);
        if (usuario == null) {
            return ResponseEntity.notFound().build();
        }

        usuario.setNombre(request.nombre().trim());
        usuario.setApellido(request.apellido().trim());
        usuario.setEmail(request.email().trim());
        usuario.setFecha(request.fecha());
        return ResponseEntity.ok(toProfileResponse(usuarioRepository.save(usuario)));
    }

    @PutMapping("/change-password")
    @SecurityRequirement(name = "bearerAuth")
    @Transactional
    @Operation(summary = "Cambiar la contraseña autenticada", description = "Verifica la contraseña actual y guarda la nueva encriptada")
    public ResponseEntity<?> changePassword(
            @AuthenticationPrincipal UserDetails authenticatedUser,
            @Valid @RequestBody PasswordChangeRequest request) {
        if (request.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "La contraseña excede el límite permitido"));
        }

        Usuario usuario = usuarioRepository.findByUsernameIgnoreCase(authenticatedUser.getUsername())
                .orElse(null);
        if (usuario == null) {
            return ResponseEntity.notFound().build();
        }
        if (!passwordEncoder.matches(request.currentPassword(), usuario.getPassword())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "La contraseña actual es incorrecta"));
        }
        if (passwordEncoder.matches(request.newPassword(), usuario.getPassword())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "La nueva contraseña debe ser distinta a la actual"));
        }

        usuario.setPassword(passwordEncoder.encode(request.newPassword()));
        usuarioRepository.save(usuario);
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada correctamente"));
    }

    private AccountProfileResponse toProfileResponse(Usuario usuario) {
        String rol = usuario.getRol() == null || usuario.getRol().isBlank()
                ? "CLIENTE"
                : usuario.getRol().toUpperCase().replaceFirst("^ROLE_", "");
        return new AccountProfileResponse(
                usuario.getUsername(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getEmail(),
                usuario.getFecha(),
                rol);
    }
}