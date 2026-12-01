package com.example.backEnd.service;

import com.example.backEnd.model.Cupon;
import com.example.backEnd.repository.CuponRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CuponService {

    private static final Pattern PORCENTAJE = Pattern.compile("^(\\d{1,3})\\s*%$");
    private static final Pattern MONTO = Pattern.compile("^\\$?\\s*(\\d+(?:\\.\\d{3})*)$");

    private final CuponRepository cuponRepository;

    public CuponService(CuponRepository cuponRepository) {
        this.cuponRepository = cuponRepository;
    }

    public Cupon obtenerCuponValido(String codigo) {
        String codigoNormalizado = codigo == null ? "" : codigo.trim();
        Cupon cupon = cuponRepository.findByCodigoIgnoreCase(codigoNormalizado)
                .orElseThrow(() -> new IllegalArgumentException("El código de descuento no existe."));
        if (!"Activo".equalsIgnoreCase(cupon.getEstado())) {
            throw new IllegalArgumentException("Este cupón está inactivo.");
        }

        LocalDate hoy = LocalDate.now();
        if (cupon.getInicio() != null && hoy.isBefore(cupon.getInicio())) {
            throw new IllegalArgumentException("Este cupón todavía no está vigente.");
        }
        if (cupon.getVencimiento() != null && hoy.isAfter(cupon.getVencimiento())) {
            throw new IllegalArgumentException("Este cupón ya venció.");
        }
        interpretarDescuento(cupon.getDescuento());
        return cupon;
    }

    public CouponDiscount calcularDescuento(String codigo, BigDecimal subtotal) {
        Cupon cupon = obtenerCuponValido(codigo);
        DiscountDefinition definition = interpretarDescuento(cupon.getDescuento());
        BigDecimal descuento = definition.tipo().equals("porcentaje")
                ? subtotal.multiply(definition.valor())
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                : definition.valor();
        if (descuento.compareTo(subtotal) > 0) {
            descuento = subtotal;
        }
        return new CouponDiscount(
                cupon.getCodigo(),
                definition.tipo(),
                definition.valor(),
                descuento);
    }

    public DiscountDefinition interpretarDescuento(String descuento) {
        if (descuento == null || descuento.isBlank()) {
            throw new IllegalArgumentException("El descuento del cupón no es válido.");
        }

        String normalizado = descuento.trim().toLowerCase(Locale.ROOT)
                .replaceFirst("\\s+de\\s+(rebaja|descuento)$", "")
                .trim();
        Matcher porcentaje = PORCENTAJE.matcher(normalizado);
        if (porcentaje.matches()) {
            int valor = Integer.parseInt(porcentaje.group(1));
            if (valor < 1 || valor > 100) {
                throw new IllegalArgumentException("El porcentaje debe estar entre 1 y 100.");
            }
            return new DiscountDefinition("porcentaje", BigDecimal.valueOf(valor));
        }

        Matcher monto = MONTO.matcher(normalizado);
        if (monto.matches()) {
            String valorNumerico = monto.group(1).replace(".", "");
            BigDecimal valor = new BigDecimal(valorNumerico);
            if (valor.signum() <= 0) {
                throw new IllegalArgumentException("El monto del descuento debe ser mayor que cero.");
            }
            return new DiscountDefinition("monto", valor);
        }
        throw new IllegalArgumentException("Usa un descuento porcentual, por ejemplo 20%, o un monto, por ejemplo $5.000.");
    }

    public record DiscountDefinition(String tipo, BigDecimal valor) {
    }

    public record CouponDiscount(
            String codigo,
            String tipo,
            BigDecimal valor,
            BigDecimal descuento) {
    }
}
