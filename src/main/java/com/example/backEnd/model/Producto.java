package com.example.backEnd.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Entity
@Table(name = "producto")
@Data
public class Producto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nombre;
    private String titulo;
    private Double precio;
    private String genero;
    private String editorial;
    private String autor;
    private String descripcion;
    private String img;

    @jakarta.persistence.Column(columnDefinition = "LONGTEXT")
    private String imagen;

    private Integer stock;
    private Boolean ofertaActiva;
    private Integer descuentoPorcentaje;
    private Boolean masVendido;
    private Integer ordenMasVendido;
    private Boolean destacadoCarrusel;
    private Integer ordenCarrusel;

    @ManyToOne
    @JoinColumn(name = "genero_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Genero generoEntidad;

    @OneToMany(mappedBy = "producto")
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<ItemCarrito> itemsCarrito = new ArrayList<>();

    @OneToMany(mappedBy = "producto")
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<ItemPedido> itemsPedido = new ArrayList<>();
}
