package com.example.backEnd.config;

import com.example.backEnd.model.Producto;
import com.example.backEnd.model.Usuario;
import com.example.backEnd.repository.ProductoRepository;
import com.example.backEnd.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(DataInitializer.class);

    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminPassword;

    public DataInitializer(UsuarioRepository usuarioRepository,
                           ProductoRepository productoRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.admin.password:}") String adminPassword) {
        this.usuarioRepository = usuarioRepository;
        this.productoRepository = productoRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        // 1. Asegurar usuario ADMIN
        Usuario admin = usuarioRepository.findByUsername("admin").orElseGet(() -> {
            if (adminPassword.isBlank()) {
                throw new IllegalStateException(
                        "Define ADMIN_INITIAL_PASSWORD para crear la cuenta de administrador inicial.");
            }
            Usuario nuevo = new Usuario();
            nuevo.setUsername("admin");
            nuevo.setPassword(passwordEncoder.encode(adminPassword));
            return nuevo;
        });
        admin.setRol("ADMIN");
        usuarioRepository.save(admin);

        // 2. Precargar catálogo inicial de 14 mangas si la BD está vacía
        if (productoRepository.count() == 0) {
            List<Producto> catalogoInicial = List.of(
                crearManga("Golden Kamuy 01", "seinen", "ovni", "satoru-noda", 12990.0, "/img/Mangas/Golden kamuy 01.png", "Búsqueda de oro en Hokkaido", true, 2, false, null),
                crearManga("Jujutsu Kaisen 29", "shonen", "panini", "gege-akutami", 15990.0, "/img/Mangas/Jujutsu kaisen 29.jpg", "Batalla decisiva en Shinjuku", true, 4, false, null),
                crearManga("Chainsaw Man 24", "shonen", "norma", "tatsuki-fujimoto", 13490.0, "/img/Mangas/Chainsaw man 24.png", "Arco del Demonio de la Guerra", false, null, true, 4),
                crearManga("One piece 59", "shonen", "ivrea", "eiichiro-oda", 9990.0, "/img/Mangas/One piece 59.jpg", "Guerra de Marineford", true, 7, false, null),
                crearManga("Inuyasha 25", "shonen", "ivrea", "rumiko-takahashi", 11990.0, "/img/Mangas/Inuyasha 25.jpg", "La perla de Shikon", true, 3, false, null),
                crearManga("Berserk 01", "seinen", "panini", "kentaro-miura", 24990.0, "/img/Mangas/Berserk 01.jpg", "Edición definitiva de lujo", false, null, true, 1),
                crearManga("Blue lock 11", "shonen", "ivrea", "muneyuki-kaneshiro", 12490.0, "/img/Mangas/Blue lock 11.jpg", "Arco de selección secundaria", false, null, true, 2),
                crearManga("Mashle 17", "shonen", "panini", "hajime-komoto", 10990.0, "/img/Mangas/Mashle 17.jpg", "Magia y músculos", true, 5, false, null),
                crearManga("Shingeki no kyojin 22", "seinen", "ovni", "hajime-isayama", 17990.0, "/img/Mangas/Shingeki 22.jpg", "Más allá de los muros", true, 10, false, null),
                crearManga("Saint Seiya: The lost canva 01", "shonen", "panini", "masami-kurumada", 11490.0, "/img/Mangas/Saint seya the lost canva 01.jpg", "Guerra Santa del Siglo XVIII", true, 9, false, null),
                crearManga("Rurouni kenshin 12", "shonen", "norma", "nobuhiro-watsuki", 9490.0, "/img/Mangas/Rurouni kenshin 12.jpg", "Kyoto en llamas", true, 8, false, null),
                crearManga("Demon slayer 08", "shonen", "ivrea", "koyoharu-gotouge", 10990.0, "/img/Mangas/Demon slayer 08.png", "Tren infinito", true, 1, false, null),
                crearManga("My hero academia 05", "shonen", "ivrea", "kohei-horikoshi", 9990.0, "/img/Mangas/My hero academia 05.jpg", "Festival deportivo U.A.", true, 6, false, null),
                crearManga("Blue period 06", "seinen", "panini", "tsubasa-yamaguchi", 14990.0, "/img/Mangas/Blue period 06.jpg", "Exámenes de admisión de Tokio", false, null, true, 3)
            );
            productoRepository.saveAll(catalogoInicial);
            LOGGER.info("Catálogo inicial cargado.");
        }
    }

    private Producto crearManga(String titulo, String genero, String editorial, String autor,
                                Double precio, String img, String descripcion,
                                Boolean masVendido, Integer ordenMasVendido,
                                Boolean destacadoCarrusel, Integer ordenCarrusel) {
        Producto p = new Producto();
        p.setNombre(titulo);
        p.setTitulo(titulo);
        p.setGenero(genero);
        p.setEditorial(editorial);
        p.setAutor(autor);
        p.setPrecio(precio);
        p.setImg(img);
        p.setImagen(img);
        p.setDescripcion(descripcion);
        p.setStock(10);
        p.setOfertaActiva(false);
        p.setDescuentoPorcentaje(0);
        p.setMasVendido(masVendido);
        p.setOrdenMasVendido(ordenMasVendido);
        p.setDestacadoCarrusel(destacadoCarrusel);
        p.setOrdenCarrusel(ordenCarrusel);
        return p;
    }
}