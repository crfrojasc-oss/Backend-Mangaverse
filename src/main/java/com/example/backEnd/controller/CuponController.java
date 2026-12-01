package com.example.backEnd.controller;

import com.example.backEnd.dto.CouponRequest;
import com.example.backEnd.dto.CouponResponse;
import com.example.backEnd.dto.CouponValidationRequest;
import com.example.backEnd.dto.CouponValidationResponse;
import com.example.backEnd.model.Cupon;
import com.example.backEnd.repository.CuponRepository;
import com.example.backEnd.service.CuponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/cupones")
@Tag(name = "Cupones", description = "Administración y validación de descuentos")
public class CuponController {

    private static final Set<String> ESTADOS = Set.of("Activo", "Inactivo");

    private final CuponRepository cuponRepository;
    private final CuponService cuponService;

    public CuponController(CuponRepository cuponRepository, CuponService cuponService) {
        this.cuponRepository = cuponRepository;
        this.cuponService = cuponService;
    }

    @GetMapping
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Listar cupones", description = "Lista los cupones disponibles para administración (ADMIN)")
    public List<CouponResponse> listar() {
        return cuponRepository.findAllByOrderByIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Crear cupón", description = "Crea un descuento (ADMIN)")
    public ResponseEntity<?> crear(@Valid @RequestBody CouponRequest request) {
        String codigo = request.codigo().trim().toUpperCase();
        ResponseEntity<?> error = validarRequest(request);
        if (error != null) {
            return error;
        }
        if (cuponRepository.existsByCodigoIgnoreCase(codigo)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ya existe un cupón con ese código."));
        }

        Cupon cupon = new Cupon();
        aplicarRequest(cupon, request, codigo);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(cuponRepository.save(cupon)));
    }

    @PutMapping("/{id}")
    @Transactional
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualizar cupón", description = "Actualiza un descuento existente (ADMIN)")
    public ResponseEntity<?> actualizar(@PathVariable Long id, @Valid @RequestBody CouponRequest request) {
        String codigo = request.codigo().trim().toUpperCase();
        ResponseEntity<?> error = validarRequest(request);
        if (error != null) {
            return error;
        }
        Cupon cupon = cuponRepository.findById(id).orElse(null);
        if (cupon == null) {
            return ResponseEntity.notFound().build();
        }
        boolean codigoUsadoPorOtro = cuponRepository.findByCodigoIgnoreCase(codigo)
                .filter(encontrado -> !encontrado.getId().equals(id))
                .isPresent();
        if (codigoUsadoPorOtro) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ya existe un cupón con ese código."));
        }

        aplicarRequest(cupon, request, codigo);
        return ResponseEntity.ok(toResponse(cuponRepository.save(cupon)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Eliminar cupón", description = "Elimina un descuento (ADMIN)")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        Cupon cupon = cuponRepository.findById(id).orElse(null);
        if (cupon == null) {
            return ResponseEntity.notFound().build();
        }
        if (!cupon.getCarritos().isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "No se puede eliminar un cupón asociado a un carrito."));
        }
        cuponRepository.delete(cupon);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/validar")
    @Operation(summary = "Validar cupón", description = "Valida la vigencia de un código y calcula un descuento preliminar")
    public ResponseEntity<?> validar(@Valid @RequestBody CouponValidationRequest request) {
        try {
            CuponService.CouponDiscount descuento =
                    cuponService.calcularDescuento(request.codigo(), request.subtotal());
            return ResponseEntity.ok(new CouponValidationResponse(
                    descuento.codigo(),
                    descuento.tipo(),
                    descuento.valor(),
                    descuento.descuento()));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
        }
    }

    private ResponseEntity<?> validarRequest(CouponRequest request) {
        if (request.vencimiento().isBefore(request.inicio())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "La fecha de vencimiento no puede ser anterior a la fecha de inicio."));
        }
        if (!ESTADOS.contains(request.estado())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "El estado del cupón no es válido."));
        }
        try {
            cuponService.interpretarDescuento(request.descuento());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
        }
        return null;
    }

    private void aplicarRequest(Cupon cupon, CouponRequest request, String codigo) {
        cupon.setCodigo(codigo);
        cupon.setDescuento(request.descuento().trim());
        cupon.setInicio(request.inicio());
        cupon.setVencimiento(request.vencimiento());
        cupon.setEstado(request.estado());
    }

    private CouponResponse toResponse(Cupon cupon) {
        return new CouponResponse(
                cupon.getId(),
                cupon.getCodigo(),
                cupon.getDescuento(),
                cupon.getInicio(),
                cupon.getVencimiento(),
                cupon.getEstado());
    }
}
